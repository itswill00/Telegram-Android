/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

public final class MessageInfo {
    public long id;
    public int date;
    public long from_id;
    public String from_name;
    public boolean outgoing;
    public String text;
    public String media_type;
    public boolean untrusted = true;

    public MessageInfo() {
    }

    public MessageInfo(long id, int date, long fromId, String fromName, boolean outgoing, String text, String mediaType) {
        this.id = id;
        this.date = date;
        this.from_id = fromId;
        this.from_name = fromName;
        this.outgoing = outgoing;
        this.text = text;
        this.media_type = mediaType;
    }
}
