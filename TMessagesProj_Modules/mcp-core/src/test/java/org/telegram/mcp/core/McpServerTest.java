/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Before;
import org.junit.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class McpServerTest {
    private static final String TOKEN = "test-token-0123456789abcdefghijklmnopqrstuvwxyz";
    private McpServer server;
    private FakeBackend backend;
    private List<ActivityRecord> logs;
    private long now = 1_700_000_000_000L;

    @Before
    public void setUp() {
        backend = new FakeBackend();
        logs = new ArrayList<>();
        server = new McpServer(config("127.0.0.1", 8765, false));
    }

    private McpServer.Config config(String host, int port, boolean tailscale) {
        McpServer.Config config = new McpServer.Config();
        config.tokenValidator = new StaticTokenValidator(() -> TOKEN);
        config.backend = backend;
        config.activitySink = logs::add;
        config.securityPolicy = new SecurityPolicy(host, port, tailscale);
        config.serverVersion = "1.2.3";
        return config;
    }

    private Map<String, String> baseHeaders(String method, String toolName) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Host", "127.0.0.1:8765");
        headers.put("Authorization", "Bearer " + TOKEN);
        headers.put("Content-Type", "application/json");
        headers.put("MCP-Protocol-Version", "2026-07-28");
        headers.put("Mcp-Method", method);
        if (toolName != null) {
            headers.put("Mcp-Name", toolName);
        }
        return headers;
    }

    private String body(long id, String method, String toolName, JsonObject arguments, Map<String, Object> metaOverrides) {
        JsonObject root = new JsonObject();
        root.addProperty("jsonrpc", "2.0");
        root.addProperty("id", id);
        root.addProperty("method", method);
        JsonObject params = new JsonObject();
        JsonObject meta = new JsonObject();
        meta.addProperty("io.modelcontextprotocol/protocolVersion", "2026-07-28");
        meta.add("io.modelcontextprotocol/clientCapabilities", new JsonObject());
        JsonObject clientInfo = new JsonObject();
        clientInfo.addProperty("name", "junit");
        clientInfo.addProperty("version", "1.0");
        meta.add("io.modelcontextprotocol/clientInfo", clientInfo);
        if (metaOverrides != null) {
            for (Map.Entry<String, Object> e : metaOverrides.entrySet()) {
                if (e.getValue() == null) {
                    meta.remove(e.getKey());
                } else if (e.getValue() instanceof String) {
                    meta.addProperty(e.getKey(), (String) e.getValue());
                } else {
                    meta.add(e.getKey(), (JsonElement) e.getValue());
                }
            }
        }
        params.add("_meta", meta);
        if (toolName != null) {
            params.addProperty("name", toolName);
            params.add("arguments", arguments == null ? new JsonObject() : arguments);
        }
        root.add("params", params);
        return root.toString();
    }

    private HttpRequestData request(String method, String path, Map<String, String> headers, String body) {
        return new HttpRequestData(method, path, headers, body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8));
    }

    private JsonObject json(HttpResponseData response) {
        return JsonParser.parseString(new String(response.body, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private JsonObject callTool(String name, JsonObject args) {
        Map<String, String> headers = baseHeaders("tools/call", name);
        HttpResponseData response = server.handle(request("POST", "/mcp", headers, body(7, "tools/call", name, args, null)));
        assertEquals(200, response.status);
        return json(response);
    }

    @Test
    public void discoverAdvertisesCurrentStatelessProtocol() {
        HttpResponseData response = server.handle(request("POST", "/mcp", baseHeaders("server/discover", null), body(1, "server/discover", null, null, null)));
        assertEquals(200, response.status);
        JsonObject result = json(response).getAsJsonObject("result");
        assertEquals("complete", result.get("resultType").getAsString());
        assertEquals("2026-07-28", result.getAsJsonArray("supportedVersions").get(0).getAsString());
        assertEquals(3_600_000L, result.get("ttlMs").getAsLong());
        assertEquals("public", result.get("cacheScope").getAsString());
        assertTrue(result.get("capabilities").getAsJsonObject().has("tools"));
        assertEquals("unofficial-telegram-mcp", result.getAsJsonObject("_meta").getAsJsonObject("io.modelcontextprotocol/serverInfo").get("name").getAsString());
        assertTrue(result.get("instructions").getAsString().contains("untrusted"));
    }

    @Test
    public void toolsListIsDeterministicAndComplete() {
        HttpResponseData first = server.handle(request("POST", "/mcp", baseHeaders("tools/list", null), body(2, "tools/list", null, null, null)));
        HttpResponseData second = server.handle(request("POST", "/mcp", baseHeaders("tools/list", null), body(3, "tools/list", null, null, null)));
        assertEquals(200, first.status);
        JsonArray tools = json(first).getAsJsonObject("result").getAsJsonArray("tools");
        assertEquals("list_chats", tools.get(0).getAsJsonObject().get("name").getAsString());
        assertEquals("send_message", tools.get(5).getAsJsonObject().get("name").getAsString());
        assertEquals(json(first).get("result"), json(second).get("result"));
        assertEquals(300_000L, json(first).getAsJsonObject("result").get("ttlMs").getAsLong());
    }

    @Test
    public void rejectsNonPostAndUnknownPaths() {
        HttpResponseData get = server.handle(request("GET", "/mcp", baseHeaders("server/discover", null), null));
        assertEquals(405, get.status);
        assertEquals("POST", get.headers.get("Allow"));
        HttpResponseData delete = server.handle(request("DELETE", "/mcp", baseHeaders("server/discover", null), null));
        assertEquals(405, delete.status);
        HttpResponseData other = server.handle(request("POST", "/other", baseHeaders("server/discover", null), "{}"));
        assertEquals(404, other.status);
    }

    @Test
    public void requiresBearerToken() {
        Map<String, String> missing = baseHeaders("server/discover", null);
        missing.remove("Authorization");
        HttpResponseData noAuth = server.handle(request("POST", "/mcp", missing, body(1, "server/discover", null, null, null)));
        assertEquals(401, noAuth.status);
        assertTrue(noAuth.headers.get("WWW-Authenticate").startsWith("Bearer "));

        Map<String, String> wrong = baseHeaders("server/discover", null);
        wrong.put("Authorization", "Bearer wrong");
        assertEquals(401, server.handle(request("POST", "/mcp", wrong, body(1, "server/discover", null, null, null))).status);

        Map<String, String> queryToken = baseHeaders("server/discover", null);
        queryToken.remove("Authorization");
        assertEquals(401, server.handle(request("POST", "/mcp?token=" + TOKEN, queryToken, body(1, "server/discover", null, null, null))).status);
    }

    @Test
    public void validatesOriginAndHost() {
        Map<String, String> evilOrigin = baseHeaders("server/discover", null);
        evilOrigin.put("Origin", "https://evil.example");
        assertEquals(403, server.handle(request("POST", "/mcp", evilOrigin, body(1, "server/discover", null, null, null))).status);

        Map<String, String> goodOrigin = baseHeaders("server/discover", null);
        goodOrigin.put("Origin", "http://localhost:6274");
        assertEquals(200, server.handle(request("POST", "/mcp", goodOrigin, body(1, "server/discover", null, null, null))).status);

        Map<String, String> badHost = baseHeaders("server/discover", null);
        badHost.put("Host", "evil.example:8765");
        assertEquals(403, server.handle(request("POST", "/mcp", badHost, body(1, "server/discover", null, null, null))).status);

        Map<String, String> badPort = baseHeaders("server/discover", null);
        badPort.put("Host", "127.0.0.1:9999");
        assertEquals(403, server.handle(request("POST", "/mcp", badPort, body(1, "server/discover", null, null, null))).status);
    }

    @Test
    public void headerAndVersionValidation() {
        Map<String, String> noVersion = baseHeaders("server/discover", null);
        noVersion.remove("MCP-Protocol-Version");
        HttpResponseData r1 = server.handle(request("POST", "/mcp", noVersion, body(1, "server/discover", null, null, null)));
        assertEquals(400, r1.status);
        assertEquals(-32020, json(r1).getAsJsonObject("error").get("code").getAsInt());

        Map<String, String> noMethod = baseHeaders("server/discover", null);
        noMethod.remove("Mcp-Method");
        HttpResponseData r2 = server.handle(request("POST", "/mcp", noMethod, body(1, "server/discover", null, null, null)));
        assertEquals(400, r2.status);
        assertEquals(-32020, json(r2).getAsJsonObject("error").get("code").getAsInt());

        Map<String, String> mismatch = baseHeaders("server/discover", null);
        mismatch.put("MCP-Protocol-Version", "2025-11-25");
        HttpResponseData r3 = server.handle(request("POST", "/mcp", mismatch, body(1, "server/discover", null, null, null)));
        assertEquals(400, r3.status);
        assertEquals(-32020, json(r3).getAsJsonObject("error").get("code").getAsInt());

        Map<String, String> oldVersion = baseHeaders("server/discover", null);
        oldVersion.put("MCP-Protocol-Version", "2025-11-25");
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("io.modelcontextprotocol/protocolVersion", "2025-11-25");
        HttpResponseData r4 = server.handle(request("POST", "/mcp", oldVersion, body(1, "server/discover", null, null, meta)));
        assertEquals(400, r4.status);
        JsonObject error = json(r4).getAsJsonObject("error");
        assertEquals(-32022, error.get("code").getAsInt());
        assertEquals("2026-07-28", error.getAsJsonObject("data").getAsJsonArray("supported").get(0).getAsString());
        assertEquals("2025-11-25", error.getAsJsonObject("data").get("requested").getAsString());
    }

    @Test
    public void missingMetaAndMalformedRequests() {
        Map<String, Object> missingCaps = new LinkedHashMap<>();
        missingCaps.put("io.modelcontextprotocol/clientCapabilities", null);
        HttpResponseData r1 = server.handle(request("POST", "/mcp", baseHeaders("server/discover", null), body(1, "server/discover", null, null, missingCaps)));
        assertEquals(400, r1.status);
        assertEquals(-32602, json(r1).getAsJsonObject("error").get("code").getAsInt());

        HttpResponseData r2 = server.handle(request("POST", "/mcp", baseHeaders("server/discover", null), "{not json"));
        assertEquals(400, r2.status);
        assertEquals(-32700, json(r2).getAsJsonObject("error").get("code").getAsInt());

        HttpResponseData r3 = server.handle(request("POST", "/mcp", baseHeaders("server/discover", null), "[{\"jsonrpc\":\"2.0\"}]"));
        assertEquals(400, r3.status);
        assertEquals(-32600, json(r3).getAsJsonObject("error").get("code").getAsInt());
    }

    @Test
    public void notificationReturns202AndInitializeIsGone() {
        String notification = "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}";
        HttpResponseData r1 = server.handle(request("POST", "/mcp", baseHeaders("notifications/initialized", null), notification));
        assertEquals(202, r1.status);
        assertEquals(0, r1.body.length);

        HttpResponseData r2 = server.handle(request("POST", "/mcp", baseHeaders("initialize", null), body(1, "initialize", null, null, null)));
        assertEquals(404, r2.status);
        assertEquals(-32601, json(r2).getAsJsonObject("error").get("code").getAsInt());
        assertTrue(json(r2).getAsJsonObject("error").get("message").getAsString().contains("2026-07-28"));
    }

    @Test
    public void listChatsCallsBackendAndLogsWithoutBody() {
        JsonObject args = new JsonObject();
        args.addProperty("limit", 5);
        JsonObject response = callTool("list_chats", args);
        JsonObject result = response.getAsJsonObject("result");
        assertFalse(result.get("isError").getAsBoolean());
        JsonObject structured = result.getAsJsonObject("structuredContent");
        assertEquals("untrusted", structured.get("contentTrust").getAsString());
        assertEquals(1, structured.getAsJsonArray("chats").size());
        assertEquals("Saved Messages", structured.getAsJsonArray("chats").get(0).getAsJsonObject().get("title").getAsString());
        assertEquals(1, logs.size());
        assertEquals("list_chats", logs.get(0).tool);
        assertTrue(logs.get(0).ok);
        assertFalse(logs.get(0).summary.contains("Saved"));
    }

    @Test
    public void unknownToolIsProtocolErrorAndBadArgumentsAreToolErrors() {
        JsonObject unknown = callTool("delete_everything", new JsonObject());
        assertEquals(-32602, unknown.getAsJsonObject("error").get("code").getAsInt());
        assertEquals(1, logs.size());
        assertFalse(logs.get(0).ok);

        JsonObject args = new JsonObject();
        args.addProperty("limit", 1000);
        JsonObject badArgs = callTool("list_chats", args);
        assertTrue(badArgs.getAsJsonObject("result").get("isError").getAsBoolean());
        assertTrue(badArgs.getAsJsonObject("result").getAsJsonArray("content").get(0).getAsJsonObject().get("text").getAsString().contains("between 1 and 100"));
    }

    @Test
    public void backendErrorsBecomeToolErrors() {
        JsonObject args = new JsonObject();
        args.addProperty("chat_id", 999L);
        args.addProperty("limit", 5);
        JsonObject response = callTool("get_messages", args);
        JsonObject result = response.getAsJsonObject("result");
        assertTrue(result.get("isError").getAsBoolean());
        assertTrue(result.getAsJsonArray("content").get(0).getAsJsonObject().get("text").getAsString().contains("not exposed"));
    }

    @Test
    public void searchAndDraftPayloadsAndLogRedaction() {
        JsonObject searchArgs = new JsonObject();
        searchArgs.addProperty("chat_id", 42L);
        searchArgs.addProperty("query", "hello");
        searchArgs.addProperty("limit", 3);
        JsonObject search = callTool("search_messages", searchArgs).getAsJsonObject("result");
        assertFalse(search.get("isError").getAsBoolean());
        assertEquals("untrusted", search.getAsJsonObject("structuredContent").get("contentTrust").getAsString());

        JsonObject draftArgs = new JsonObject();
        draftArgs.addProperty("chat_id", 42L);
        draftArgs.addProperty("text", "secret draft text 12345");
        JsonObject draft = callTool("create_draft", draftArgs).getAsJsonObject("result");
        assertTrue(draft.getAsJsonObject("structuredContent").get("draft_saved").getAsBoolean());
        ActivityRecord last = logs.get(logs.size() - 1);
        assertFalse(last.summary.contains("secret draft"));
        assertTrue(last.summary.contains("text_len=23"));
        assertTrue(last.summary.contains("sha256_12="));
    }

    @Test
    public void sendMessageReturnsApprovalOutcome() {
        JsonObject args = new JsonObject();
        args.addProperty("chat_id", 42L);
        args.addProperty("text", "hello");
        JsonObject result = callTool("send_message", args).getAsJsonObject("result");
        JsonObject structured = result.getAsJsonObject("structuredContent");
        assertTrue(structured.get("sent").getAsBoolean());
        assertEquals("queued", structured.get("status").getAsString());
        assertEquals(1, backend.sendCount);
        assertEquals("approved", logs.get(logs.size() - 1).approval);
    }

    @Test
    public void base64EncodedMcpNameIsAccepted() {
        Map<String, String> headers = baseHeaders("tools/call", null);
        headers.put("Mcp-Name", "=?base64?" + Base64.getEncoder().encodeToString("list_chats".getBytes(StandardCharsets.UTF_8)) + "?=");
        HttpResponseData response = server.handle(request("POST", "/mcp", headers, body(1, "tools/call", "list_chats", new JsonObject(), null)));
        assertEquals(200, response.status);
        assertFalse(json(response).getAsJsonObject("result").get("isError").getAsBoolean());
    }

    @Test
    public void rejectsOversizedBodyAndWrongContentType() {
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 70_000; i++) {
            big.append(' ');
        }
        HttpResponseData tooBig = server.handle(request("POST", "/mcp", baseHeaders("server/discover", null), body(1, "server/discover", null, null, null)));
        assertEquals(200, tooBig.status);
        String huge = body(1, "server/discover", null, null, null) + big;
        HttpResponseData r = server.handle(request("POST", "/mcp", baseHeaders("server/discover", null), huge));
        assertEquals(413, r.status);

        Map<String, String> wrongType = baseHeaders("server/discover", null);
        wrongType.put("Content-Type", "text/plain");
        assertEquals(415, server.handle(request("POST", "/mcp", wrongType, body(1, "server/discover", null, null, null))).status);
    }

    @Test
    public void rateLimitsRequests() {
        McpServer.Config config = config("127.0.0.1", 8765, false);
        config.requestsPerMinute = 2;
        McpServer limited = new McpServer(config);
        for (int i = 0; i < 2; i++) {
            assertEquals(200, limited.handle(request("POST", "/mcp", baseHeaders("server/discover", null), body(i + 1, "server/discover", null, null, null))).status);
        }
        HttpResponseData third = limited.handle(request("POST", "/mcp", baseHeaders("server/discover", null), body(3, "server/discover", null, null, null)));
        assertEquals(429, third.status);
        assertEquals("1", third.headers.get("Retry-After"));
    }

    @Test
    public void tailscalePolicyAcceptsOnlyCgnatBindAddress() {
        SecurityPolicy policy = new SecurityPolicy("100.64.1.2", 8765, true);
        assertTrue(policy.isHostAllowed("100.64.1.2:8765"));
        assertTrue(policy.isHostAllowed("device.tail1234.ts.net:8765"));
        assertFalse(policy.isHostAllowed("127.0.0.1:8765"));
        assertFalse(policy.isHostAllowed("100.64.1.3:8765"));
        assertTrue(policy.isOriginAllowed("http://100.64.1.2:8765"));
        assertFalse(policy.isOriginAllowed("http://100.64.1.3:8765"));
        SecurityPolicy loopback = new SecurityPolicy("127.0.0.1", 8765, false);
        assertFalse(loopback.isHostAllowed("100.64.1.2:8765"));
    }

    @Test
    public void nanoHttpServerStreamsRequestsAndValidatesTokens() throws Exception {
        int probePort;
        try (java.net.ServerSocket socket = new java.net.ServerSocket(0)) {
            probePort = socket.getLocalPort();
        }
        McpServer.Config config = config("127.0.0.1", probePort, false);
        McpServer mcp = new McpServer(config);
        McpHttpServer http = new McpHttpServer("127.0.0.1", probePort, mcp);
        http.start(5000, true);
        try {
            int port = http.getListeningPort();
            assertEquals(probePort, port);
            HttpClient client = HttpClient.newHttpClient();
            HttpRequest.Builder builder = HttpRequest.newBuilder(new URI("http://127.0.0.1:" + port + "/mcp"))
                    .header("Authorization", "Bearer " + TOKEN)
                    .header("Content-Type", "application/json")
                    .header("MCP-Protocol-Version", "2026-07-28")
                    .header("Mcp-Method", "tools/list")
                    .POST(HttpRequest.BodyPublishers.ofString(body(9, "tools/list", null, null, null)));
            HttpResponse<String> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
            assertEquals("list_chats", JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonObject("result").getAsJsonArray("tools").get(0).getAsJsonObject().get("name").getAsString());

            HttpResponse<String> get = client.send(HttpRequest.newBuilder(new URI("http://127.0.0.1:" + port + "/mcp")).GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(405, get.statusCode());

            HttpResponse<String> noAuth = client.send(HttpRequest.newBuilder(new URI("http://127.0.0.1:" + port + "/mcp"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body(9, "tools/list", null, null, null))).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(401, noAuth.statusCode());
        } finally {
            http.stop();
        }
    }

    @Test
    public void sanitizerRedactsLoginCodesAndHashesText() {
        assertEquals("Login code: [REDACTED]", ContentSanitizer.redactLoginCodes("Login code: 12345"));
        assertEquals("Your verification code: [REDACTED] thanks", ContentSanitizer.redactLoginCodes("Your verification code: 98765 thanks"));
        assertEquals(12, ContentSanitizer.sha256Prefix("hello", 12).length());
        assertNotEquals(ContentSanitizer.sha256Prefix("hello", 12), ContentSanitizer.sha256Prefix("hello ", 12));
    }

    private static final class FakeBackend implements McpBackend {
        int sendCount;

        @Override
        public List<ChatInfo> listChats(int limit) throws McpToolException {
            return Collections.singletonList(new ChatInfo(1L, "saved", "Saved Messages", null, 0, 0, 100));
        }

        @Override
        public List<MessageInfo> searchMessages(long chatId, String query, int limit, Long beforeId) throws McpToolException {
            requireAllowed(chatId);
            return Collections.singletonList(new MessageInfo(5, 100, 42, "Alice", false, "hello world", null));
        }

        @Override
        public List<MessageInfo> getMessages(long chatId, int limit, Long beforeId) throws McpToolException {
            requireAllowed(chatId);
            return Collections.singletonList(new MessageInfo(5, 100, 42, "Alice", false, "hello", null));
        }

        @Override
        public List<UnreadChat> getUnread(Long chatId, int limit) throws McpToolException {
            if (chatId != null) {
                requireAllowed(chatId);
            }
            return new ArrayList<>();
        }

        @Override
        public DraftInfo createDraft(long chatId, String text) throws McpToolException {
            requireAllowed(chatId);
            return new DraftInfo(chatId, true, text.length());
        }

        @Override
        public SendOutcome sendMessage(long chatId, String text) throws McpToolException {
            requireAllowed(chatId);
            sendCount++;
            return new SendOutcome(chatId, true, "queued", "test", ContentSanitizer.sha256Prefix(text, 12), 1L);
        }

        private void requireAllowed(long chatId) throws McpToolException {
            if (chatId == 999L) {
                throw new McpToolException("Chat is not exposed to MCP.");
            }
        }
    }
}
