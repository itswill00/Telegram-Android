/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

public final class DraftInfo {
    public long chat_id;
    public boolean draft_saved;
    public int text_length;

    public DraftInfo() {
    }

    public DraftInfo(long chatId, boolean saved, int textLength) {
        this.chat_id = chatId;
        this.draft_saved = saved;
        this.text_length = textLength;
    }
}
