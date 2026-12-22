/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai;

import org.telegram.mcp.core.MessageInfo;
import org.telegram.mcp.core.UnreadChat;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Formats only already-exposed, already-sanitized chat messages as untrusted context for the assistant. */
public final class AiContextBuilder {
    public static final int MAX_CONTEXT_CHARS = 12_000;

    private AiContextBuilder() {
    }

    public static String formatMessages(List<MessageInfo> newestFirst) {
        if (newestFirst == null || newestFirst.isEmpty()) {
            return "(no messages)";
        }
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        for (int i = newestFirst.size() - 1; i >= 0; i--) {
            MessageInfo m = newestFirst.get(i);
            String name = m.from_name == null || m.from_name.isEmpty() ? (m.outgoing ? "You" : "Unknown") : m.from_name;
            String text = m.text == null ? "" : m.text.replace("\r", " ").trim();
            if (text.length() > 2000) {
                text = text.substring(0, 2000) + "…";
            }
            sb.append('[').append(fmt.format(new Date((long) m.date * 1000L))).append("] ")
                    .append(name).append(": ").append(text).append('\n');
        }
        String result = sb.toString();
        if (result.length() > MAX_CONTEXT_CHARS) {
            result = result.substring(result.length() - MAX_CONTEXT_CHARS);
        }
        return result;
    }

    public static String formatUnread(List<UnreadChat> chats) {
        if (chats == null || chats.isEmpty()) {
            return "(no unread messages)";
        }
        StringBuilder sb = new StringBuilder();
        for (UnreadChat chat : chats) {
            sb.append("### Chat: ").append(chat.title == null ? "Unnamed chat" : chat.title).append('\n');
            sb.append(formatMessages(chat.messages)).append('\n');
            if (sb.length() > MAX_CONTEXT_CHARS) {
                break;
            }
        }
        return sb.toString();
    }
}
