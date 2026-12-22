/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Test-only MCP endpoint (auth bypassed) for the official conformance suite. */
public final class ConformanceServer {
    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 18081;
        McpServer.Config config = new McpServer.Config();
        config.tokenValidator = token -> true;
        config.authenticationRequired = false;
        config.securityPolicy = new SecurityPolicy("127.0.0.1", port, false);
        config.activitySink = record -> { };
        config.serverVersion = "conformance";
        config.backend = new McpBackend() {
            @Override
            public List<ChatInfo> listChats(int limit) {
                return Collections.singletonList(new ChatInfo(1L, "saved", "Saved Messages", null, 0, 0, 100));
            }

            @Override
            public List<MessageInfo> searchMessages(long chatId, String query, int limit, Long beforeId) {
                return Collections.singletonList(new MessageInfo(5, 100, 42, "Alice", false, "hello " + query, null));
            }

            @Override
            public List<MessageInfo> getMessages(long chatId, int limit, Long beforeId) {
                return Collections.singletonList(new MessageInfo(5, 100, 42, "Alice", false, "hello", null));
            }

            @Override
            public List<UnreadChat> getUnread(Long chatId, int limit) {
                return new ArrayList<>();
            }

            @Override
            public DraftInfo createDraft(long chatId, String text) {
                return new DraftInfo(chatId, true, text.length());
            }

            @Override
            public SendOutcome sendMessage(long chatId, String text) {
                return new SendOutcome(chatId, true, "queued", "conformance", ContentSanitizer.sha256Prefix(text, 12), 1L);
            }
        };
        McpHttpServer server = new McpHttpServer("127.0.0.1", port, new McpServer(config));
        server.start(5000, true);
        System.out.println("CONFORMANCE_READY port=" + server.getListeningPort());
        System.out.flush();
        Thread.sleep(Long.MAX_VALUE);
    }
}
