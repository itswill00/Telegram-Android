/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

public final class ActivityRecord {
    public long timestampMs;
    public String tool;
    public long chatId;
    public String summary;
    public boolean ok;
    public String error;
    public long durationMs;
    public String approval;

    public ActivityRecord() {
    }

    public ActivityRecord(long timestampMs, String tool, long chatId, String summary, boolean ok, String error, long durationMs, String approval) {
        this.timestampMs = timestampMs;
        this.tool = tool;
        this.chatId = chatId;
        this.summary = summary;
        this.ok = ok;
        this.error = error;
        this.durationMs = durationMs;
        this.approval = approval;
    }
}
