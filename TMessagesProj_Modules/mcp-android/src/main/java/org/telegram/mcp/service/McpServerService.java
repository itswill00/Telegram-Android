/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import org.telegram.mcp.McpConfigStore;
import org.telegram.mcp.R;
import org.telegram.mcp.McpConstants;
import org.telegram.mcp.McpRuntime;
import org.telegram.mcp.ServerController;
import org.telegram.mcp.ui.McpSettingsActivity;

/** Foreground service that keeps the local MCP server and on-phone approvals alive while enabled. */
public final class McpServerService extends Service {
    public static final String ACTION_START = "org.telegram.mcp.action.START";
    public static final String ACTION_STOP = "org.telegram.mcp.action.STOP";

    private McpRuntime runtime;

    @Override
    public void onCreate() {
        super.onCreate();
        runtime = McpRuntime.get(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            runtime.getConfig().setEnabled(false);
            runtime.getServerController().stop();
            runtime.getApprovals().cancelAll();
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        startForegroundInternal("Starting MCP server...");
        ServerController controller = runtime.getServerController();
        controller.start();
        if (controller.isRunning()) {
            String url = "http://" + controller.getBoundHost() + ":" + controller.getBoundPort() + "/mcp";
            updateNotification(url);
        } else {
            String error = controller.getError();
            runtime.getConfig().setLastError(error);
            stopForeground(true);
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void startForegroundInternal(String text) {
        Notification notification = buildNotification(text, null);
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(McpConstants.NOTIFICATION_SERVER, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(McpConstants.NOTIFICATION_SERVER, notification);
        }
    }

    private void updateNotification(String url) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify(McpConstants.NOTIFICATION_SERVER, buildNotification("Running at " + url, url));
        }
    }

    private Notification buildNotification(String text, String bigText) {
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            NotificationChannel channel = new NotificationChannel(McpConstants.CHANNEL_SERVER, "MCGram MCP server", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Shows while MCGram's local MCP server is running");
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
            builder = new Notification.Builder(this, McpConstants.CHANNEL_SERVER);
        } else {
            builder = new Notification.Builder(this);
        }
        Intent open = new Intent(this, McpSettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openIntent = PendingIntent.getActivity(this, 1, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(this, McpServerService.class).setAction(ACTION_STOP);
        PendingIntent stopIntent = PendingIntent.getService(this, 2, stop, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        builder.setSmallIcon(R.drawable.ic_stat_mcgram)
                .setContentTitle("MCGram MCP server running")
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(bigText == null ? text : bigText))
                .setContentIntent(openIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder(null, "Stop", stopIntent).build());
        return builder.build();
    }

    @Override
    public void onDestroy() {
        if (runtime != null) {
            runtime.getServerController().stop();
            runtime.getApprovals().cancelAll();
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
