/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

import java.util.List;

public interface McpBackend {
    List<ChatInfo> listChats(int limit) throws McpToolException;

    List<MessageInfo> searchMessages(long chatId, String query, int limit, Long beforeId) throws McpToolException;

    List<MessageInfo> getMessages(long chatId, int limit, Long beforeId) throws McpToolException;

    List<UnreadChat> getUnread(Long chatId, int limit) throws McpToolException;

    DraftInfo createDraft(long chatId, String text) throws McpToolException;

    SendOutcome sendMessage(long chatId, String text) throws McpToolException;
}
