/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.telegram.mcp.ui.McpApprovalActivity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** One-time, in-memory approvals for send_message. Process death, timeout, or denial always fails closed. */
public final class ApprovalManager {
    private final Context context;
    private final NotificationManager notificationManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<String, PendingApproval> pending = new ConcurrentHashMap<>();

    public ApprovalManager(Context context) {
        this.context = context.getApplicationContext();
        this.notificationManager = (NotificationManager) this.context.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    public static final class PendingApproval {
        public final String id;
        public final long chatId;
        public final String chatTitle;
        public final String text;
        public final int notificationId;
        public final CountDownLatch latch = new CountDownLatch(1);
        public final AtomicReference<String> status = new AtomicReference<>("pending");

        PendingApproval(String id, long chatId, String chatTitle, String text, int notificationId) {
            this.id = id;
            this.chatId = chatId;
            this.chatTitle = chatTitle;
            this.text = text;
            this.notificationId = notificationId;
        }
    }

    /** Blocks the HTTP worker until the phone owner approves/denies, or until timeout. */
    public String request(long chatId, String chatTitle, String text) {
        String id = UUID.randomUUID().toString();
        int notificationId = McpConstants.NOTIFICATION_APPROVAL_BASE + Math.abs(id.hashCode() % 10000);
        PendingApproval approval = new PendingApproval(id, chatId, chatTitle == null ? "chat" : chatTitle, text, notificationId);
        pending.put(id, approval);
        try {
            postNotification(approval);
            maybeOpenActivity(approval);
            boolean completed = approval.latch.await(McpConstants.APPROVAL_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            if (!completed) {
                approval.status.compareAndSet("pending", "timed_out");
            }
            return approval.status.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            approval.status.compareAndSet("pending", "cancelled");
            return approval.status.get();
        } finally {
            pending.remove(id);
            notificationManager.cancel(approval.notificationId);
        }
    }

    public PendingApproval getPending(String id) {
        return id == null ? null : pending.get(id);
    }

    /** @return true only if this call changed a still-pending request. */
    public boolean resolve(String id, boolean approved) {
        PendingApproval approval = pending.get(id);
        if (approval == null) {
            return false;
        }
        boolean changed = approval.status.compareAndSet("pending", approved ? "approved" : "denied");
        approval.latch.countDown();
        notificationManager.cancel(approval.notificationId);
        return changed;
    }

    public void cancelAll() {
        for (PendingApproval approval : pending.values()) {
            approval.status.compareAndSet("pending", "cancelled");
            approval.latch.countDown();
            notificationManager.cancel(approval.notificationId);
        }
        pending.clear();
    }

    private void postNotification(PendingApproval approval) {
        Intent intent = new Intent(context, McpApprovalActivity.class)
                .putExtra(McpApprovalActivity.EXTRA_REQUEST_ID, approval.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pendingIntent = PendingIntent.getActivity(context, approval.notificationId, intent, flags);
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(McpConstants.CHANNEL_APPROVAL, "MCP send approvals", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Requests to send a message from the MCP server");
            channel.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
            notificationManager.createNotificationChannel(channel);
            builder = new Notification.Builder(context, McpConstants.CHANNEL_APPROVAL);
        } else {
            builder = new Notification.Builder(context);
        }
        builder.setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle("Approve MCP message?")
                .setContentText("Tap to review the chat and exact text")
                .setVisibility(Notification.VISIBILITY_SECRET)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setPriority(Notification.PRIORITY_HIGH);
        notificationManager.notify(approval.notificationId, builder.build());
    }

    private void maybeOpenActivity(PendingApproval approval) {
        boolean foreground = false;
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                for (ActivityManager.RunningAppProcessInfo info : am.getRunningAppProcesses()) {
                    if (info.pid == android.os.Process.myPid()) {
                        foreground = info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;
                        break;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        if (!foreground) {
            return;
        }
        mainHandler.post(() -> {
            try {
                Intent intent = new Intent(context, McpApprovalActivity.class)
                        .putExtra(McpApprovalActivity.EXTRA_REQUEST_ID, approval.id)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
            } catch (Exception ignored) {
            }
        });
    }
}
