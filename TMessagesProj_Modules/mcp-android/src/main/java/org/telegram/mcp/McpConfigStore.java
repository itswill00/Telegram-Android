/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp;

import android.content.Context;
import android.content.SharedPreferences;

public final class McpConfigStore {
    private final SharedPreferences prefs;

    public McpConfigStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(McpConstants.PREFS, Context.MODE_PRIVATE);
    }

    public boolean isEnabled() {
        return prefs.getBoolean(McpConstants.KEY_ENABLED, false);
    }

    public void setEnabled(boolean enabled) {
        prefs.edit().putBoolean(McpConstants.KEY_ENABLED, enabled).apply();
    }

    public int getBindMode() {
        return prefs.getInt(McpConstants.KEY_BIND_MODE, McpConstants.BIND_LOOPBACK);
    }

    public void setBindMode(int mode) {
        prefs.edit().putInt(McpConstants.KEY_BIND_MODE, mode == McpConstants.BIND_TAILSCALE ? McpConstants.BIND_TAILSCALE : McpConstants.BIND_LOOPBACK).apply();
    }

    public int getPort() {
        int port = prefs.getInt(McpConstants.KEY_PORT, McpConstants.DEFAULT_PORT);
        return port >= 1024 && port <= 65535 ? port : McpConstants.DEFAULT_PORT;
    }

    public void setPort(int port) {
        prefs.edit().putInt(McpConstants.KEY_PORT, port).apply();
    }

    public int getAccount() {
        int account = prefs.getInt(McpConstants.KEY_ACCOUNT, -1);
        return account >= 0 && account < 4 ? account : -1;
    }

    public void setAccount(int account) {
        prefs.edit().putInt(McpConstants.KEY_ACCOUNT, account).apply();
    }

    public String getLastError() {
        return prefs.getString(McpConstants.KEY_LAST_ERROR, "");
    }

    public void setLastError(String error) {
        prefs.edit().putString(McpConstants.KEY_LAST_ERROR, error == null ? "" : error).apply();
    }
}
