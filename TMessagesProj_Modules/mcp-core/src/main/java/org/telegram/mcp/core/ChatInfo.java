/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

public final class ChatInfo {
    public long id;
    public String type;
    public String title;
    public String username;
    public int unread_count;
    public int unread_mentions;
    public int last_message_date;

    public ChatInfo() {
    }

    public ChatInfo(long id, String type, String title, String username, int unreadCount, int unreadMentions, int lastMessageDate) {
        this.id = id;
        this.type = type;
        this.title = title;
        this.username = username;
        this.unread_count = unreadCount;
        this.unread_mentions = unreadMentions;
        this.last_message_date = lastMessageDate;
    }
}
