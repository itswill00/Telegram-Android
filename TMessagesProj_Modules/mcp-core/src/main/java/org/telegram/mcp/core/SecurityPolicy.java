/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

import java.net.URI;
import java.util.Locale;

/** Validates browser Origin and Host headers to block DNS-rebinding and unexpected network exposure. */
public final class SecurityPolicy {
    private final String bindAddress;
    private final int port;
    private final boolean tailscaleMode;

    public SecurityPolicy(String bindAddress, int port, boolean tailscaleMode) {
        this.bindAddress = bindAddress == null ? "127.0.0.1" : bindAddress.toLowerCase(Locale.ROOT);
        this.port = port;
        this.tailscaleMode = tailscaleMode;
    }

    /** No Origin header is normal for non-browser MCP clients. Any present Origin must be loopback (or the tailsnet bind address). */
    public boolean isOriginAllowed(String origin) {
        if (origin == null || origin.trim().isEmpty()) {
            return true;
        }
        try {
            URI uri = new URI(origin.trim());
            if (!"http".equalsIgnoreCase(uri.getScheme())) {
                return false;
            }
            String host = uri.getHost();
            if (host == null) {
                return false;
            }
            host = host.toLowerCase(Locale.ROOT);
            if (tailscaleMode) {
                return host.equals(bindAddress) || host.endsWith(".ts.net");
            }
            return "localhost".equals(host) || "127.0.0.1".equals(host) || "::1".equals(host) || "[::1]".equals(host);
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isHostAllowed(String hostHeader) {
        if (hostHeader == null || hostHeader.trim().isEmpty()) {
            return false;
        }
        String value = hostHeader.trim().toLowerCase(Locale.ROOT);
        String host;
        int parsedPort = -1;
        if (value.startsWith("[")) {
            int end = value.indexOf(']');
            if (end < 0) {
                return false;
            }
            host = value.substring(1, end);
            if (value.length() > end + 1) {
                if (value.charAt(end + 1) != ':') {
                    return false;
                }
                parsedPort = parsePort(value.substring(end + 2));
                if (parsedPort < 0) {
                    return false;
                }
            }
        } else {
            int firstColon = value.indexOf(':');
            int lastColon = value.lastIndexOf(':');
            if (firstColon >= 0 && firstColon == lastColon) {
                host = value.substring(0, firstColon);
                parsedPort = parsePort(value.substring(firstColon + 1));
                if (parsedPort < 0) {
                    return false;
                }
            } else {
                host = value;
            }
        }
        if (parsedPort != -1 && parsedPort != port) {
            return false;
        }
        if (tailscaleMode) {
            return host.equals(bindAddress) || host.endsWith(".ts.net");
        }
        return "localhost".equals(host) || "127.0.0.1".equals(host) || "::1".equals(host);
    }

    private static int parsePort(String value) {
        try {
            int port = Integer.parseInt(value);
            return port > 0 && port <= 65535 ? port : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
