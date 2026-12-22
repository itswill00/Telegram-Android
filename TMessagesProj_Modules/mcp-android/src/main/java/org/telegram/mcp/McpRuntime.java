/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

public final class McpRuntime {
    private static volatile McpRuntime instance;

    private final Context appContext;
    private final McpConfigStore config;
    private final TokenStore tokens;
    private final ExposedChatsStore exposedChats;
    private final ActivityLogStore activityLog;
    private final ApprovalManager approvals;
    private final ServerController serverController;

    private McpRuntime(Context context) {
        this.appContext = context.getApplicationContext();
        this.config = new McpConfigStore(appContext);
        this.tokens = new TokenStore(appContext);
        this.exposedChats = new ExposedChatsStore(appContext);
        // Keep the audit log out of Android Auto Backup / cloud backups.
        this.activityLog = new ActivityLogStore(appContext.getNoBackupFilesDir());
        this.approvals = new ApprovalManager(appContext);
        this.serverController = new ServerController(this);
        createChannels();
    }

    public static McpRuntime get(Context context) {
        McpRuntime local = instance;
        if (local == null) {
            synchronized (McpRuntime.class) {
                local = instance;
                if (local == null) {
                    local = new McpRuntime(context);
                    instance = local;
                }
            }
        }
        return local;
    }

    private void createChannels() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) appContext.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) {
                return;
            }
            NotificationChannel server = new NotificationChannel(McpConstants.CHANNEL_SERVER, "MCP server status", NotificationManager.IMPORTANCE_LOW);
            server.setDescription("Shows while the local MCP server is running");
            nm.createNotificationChannel(server);
            NotificationChannel approval = new NotificationChannel(McpConstants.CHANNEL_APPROVAL, "MCP send approvals", NotificationManager.IMPORTANCE_HIGH);
            approval.setDescription("Requests to send a message from the MCP server");
            approval.setLockscreenVisibility(android.app.Notification.VISIBILITY_SECRET);
            nm.createNotificationChannel(approval);
        }
    }

    public Context getContext() {
        return appContext;
    }

    public McpConfigStore getConfig() {
        return config;
    }

    public TokenStore getTokens() {
        return tokens;
    }

    public ExposedChatsStore getExposedChats() {
        return exposedChats;
    }

    public ActivityLogStore getActivityLog() {
        return activityLog;
    }

    public ApprovalManager getApprovals() {
        return approvals;
    }

    public ServerController getServerController() {
        return serverController;
    }
}
