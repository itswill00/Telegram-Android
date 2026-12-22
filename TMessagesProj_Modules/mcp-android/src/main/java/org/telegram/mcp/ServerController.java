/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import org.telegram.mcp.core.McpHttpServer;
import org.telegram.mcp.core.McpServer;
import org.telegram.mcp.core.SecurityPolicy;
import org.telegram.mcp.core.StaticTokenValidator;
import org.telegram.messenger.UserConfig;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;

/** Owns the NanoHTTPD instance. Binds only 127.0.0.1 or the device's Tailscale CGNAT address. */
public final class ServerController {
    private final McpRuntime runtime;
    private McpHttpServer httpServer;
    private String boundHost;
    private int boundPort;
    private String error = "";

    ServerController(McpRuntime runtime) {
        this.runtime = runtime;
    }

    public synchronized boolean isRunning() {
        return httpServer != null && httpServer.isAlive();
    }

    public synchronized String getBoundHost() {
        return boundHost;
    }

    public synchronized int getBoundPort() {
        return boundPort;
    }

    public synchronized String getError() {
        return error;
    }

    public synchronized void start() {
        stopLocked();
        McpConfigStore config = runtime.getConfig();
        error = "";
        if (!config.isEnabled()) {
            return;
        }
        int account = config.getAccount();
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || UserConfig.getInstance(account).getClientUserId() == 0) {
            fail("No logged-in Telegram account selected. Open MCP settings again and choose enable.");
            return;
        }
        int port = config.getPort();
        int mode = config.getBindMode();
        String host;
        if (mode == McpConstants.BIND_TAILSCALE) {
            host = findTailscaleIPv4(runtime.getContext());
            if (host == null) {
                fail("Tailscale address (100.64.0.0/10 on an active VPN interface) not found. Turn on Tailscale and retry.");
                return;
            }
        } else {
            host = "127.0.0.1";
        }
        try {
            McpServer.Config serverConfig = new McpServer.Config();
            serverConfig.tokenValidator = new StaticTokenValidator(() -> runtime.getTokens().getToken());
            serverConfig.backend = new TelegramMcpBackend(runtime, account);
            serverConfig.activitySink = runtime.getActivityLog();
            serverConfig.securityPolicy = new SecurityPolicy(host, port, mode == McpConstants.BIND_TAILSCALE);
            serverConfig.serverVersion = appVersion();
            McpServer mcpServer = new McpServer(serverConfig);
            McpHttpServer candidate = new McpHttpServer(host, port, mcpServer);
            candidate.start(5000, true);
            httpServer = candidate;
            boundHost = host;
            boundPort = port;
            config.setLastError("");
        } catch (Throwable t) {
            fail("Could not start MCP server on " + host + ":" + port + " (" + t.getClass().getSimpleName() + "). Is the port already in use?");
        }
    }

    public synchronized void stop() {
        stopLocked();
    }

    private void stopLocked() {
        if (httpServer != null) {
            try {
                httpServer.stop();
            } catch (Throwable ignored) {
            }
            httpServer = null;
        }
        boundHost = null;
        boundPort = 0;
    }

    private void fail(String message) {
        error = message;
        runtime.getConfig().setLastError(message);
    }

    private String appVersion() {
        try {
            PackageInfo info = runtime.getContext().getPackageManager().getPackageInfo(runtime.getContext().getPackageName(), 0);
            return info.versionName == null ? "1.0.0" : info.versionName;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    /** Returns the device IPv4 in 100.64.0.0/10 assigned to an active VPN interface, or null. */
    public static String findTailscaleIPv4(Context context) {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) {
                return null;
            }
            Network active = cm.getActiveNetwork();
            NetworkCapabilities caps = active == null ? null : cm.getNetworkCapabilities(active);
            if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                return null;
            }
        } catch (Exception e) {
            return null;
        }
        try {
            for (NetworkInterface nif : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nif.isUp() || nif.isLoopback()) {
                    continue;
                }
                String name = nif.getName() == null ? "" : nif.getName();
                if (!name.startsWith("tun")) {
                    continue;
                }
                for (InetAddress address : Collections.list(nif.getInetAddresses())) {
                    if (!(address instanceof Inet4Address) || address.isLoopbackAddress()) {
                        continue;
                    }
                    byte[] raw = address.getAddress();
                    int first = raw[0] & 0xff;
                    int second = raw[1] & 0xff;
                    if (first == 100 && second >= 64 && second <= 127) {
                        return address.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
