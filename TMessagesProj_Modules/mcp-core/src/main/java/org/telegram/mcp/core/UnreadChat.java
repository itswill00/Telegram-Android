/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

import java.util.ArrayList;

public final class UnreadChat {
    public long chat_id;
    public String title;
    public String type;
    public int unread_count;
    public int unread_mentions;
    public ArrayList<MessageInfo> messages = new ArrayList<>();

    public UnreadChat() {
    }
}
