/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

public final class SendOutcome {
    public long chat_id;
    public boolean sent;
    /** sent, denied, timed_out, or unavailable. Never contains message text. */
    public String status;
    public String detail;
    public String text_sha256_prefix;
    public long timestamp_ms;

    public SendOutcome() {
    }

    public SendOutcome(long chatId, boolean sent, String status, String detail, String textSha256Prefix, long timestampMs) {
        this.chat_id = chatId;
        this.sent = sent;
        this.status = status;
        this.detail = detail;
        this.text_sha256_prefix = textSha256Prefix;
        this.timestamp_ms = timestampMs;
    }
}
