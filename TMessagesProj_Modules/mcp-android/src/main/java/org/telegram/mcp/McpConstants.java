/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp;

public final class McpConstants {
    public static final String PREFS = "tgmcp_prefs";
    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_BIND_MODE = "bind_mode";
    public static final String KEY_PORT = "port";
    public static final String KEY_ACCOUNT = "account";
    public static final String KEY_LAST_ERROR = "last_error";
    public static final int BIND_LOOPBACK = 0;
    public static final int BIND_TAILSCALE = 1;
    public static final int DEFAULT_PORT = 8765;
    public static final String CHANNEL_SERVER = "tgmcp_server";
    public static final String CHANNEL_APPROVAL = "tgmcp_approval";
    public static final int NOTIFICATION_SERVER = 0x4d435001;
    public static final int NOTIFICATION_APPROVAL_BASE = 0x4d435100;
    public static final long APPROVAL_TIMEOUT_MS = 120_000L;

    private McpConstants() {
    }
}
