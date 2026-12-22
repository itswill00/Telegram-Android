/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai.core;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class AiProviderTest {
    private HttpServer server;
    private int port;
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();
    private final AtomicReference<String> auth = new AtomicReference<>();
    private final AtomicReference<String> extraHeader = new AtomicReference<>();
    private volatile int status = 200;
    private volatile String contentType = "text/event-stream";
    private volatile String response = "";

    @Before
    public void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
        port = server.getAddress().getPort();
    }

    private void handle(HttpExchange exchange) throws IOException {
        path.set(exchange.getRequestURI().toString());
        auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
        extraHeader.set(exchange.getRequestHeaders().getFirst("x-api-key"));
        body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        byte[] data = response.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", contentType);
        exchange.sendResponseHeaders(status, data.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(data);
        }
    }

    @After
    public void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private static final class Collector implements AiEventListener {
        final StringBuilder text = new StringBuilder();
        final StringBuilder deltas = new StringBuilder();
        final AtomicReference<String> error = new AtomicReference<>();
        volatile boolean complete;

        @Override
        public void onDelta(String delta) {
            deltas.append(delta);
            text.append(delta);
        }

        @Override
        public void onComplete(String fullText) {
            complete = true;
            if (fullText != null) {
                text.setLength(0);
                text.append(fullText);
            }
        }

        @Override
        public void onError(String message) {
            error.set(message);
        }
    }

    private AiConfig config(String provider) {
        AiConfig c = new AiConfig();
        c.provider = provider;
        c.apiKey = "test-key";
        c.model = "test-model";
        c.baseUrl = "http://127.0.0.1:" + port + "/v1";
        return c;
    }

    private AiRequest request() {
        return new AiRequest("test-model", Arrays.asList(new AiMessage("system", "be brief"), new AiMessage("user", "hello")), 100, 0.2);
    }

    @Test
    public void openAiCompatibleStreamsSse() {
        response = "data: {\"choices\":[{\"delta\":{\"content\":\"Hel\"}}]}\n\n"
                + "data: {\"choices\":[{\"delta\":{\"content\":\"lo\"}}]}\n\n"
                + "data: [DONE]\n\n";
        Collector c = new Collector();
        new OpenAiCompatibleProvider().stream(config("openai"), request(), new AtomicBoolean(false), c);
        assertNull(c.error.get());
        assertTrue(c.complete);
        assertEquals("Hello", c.text.toString());
        assertEquals("Hello", c.deltas.toString());
        assertEquals("/v1/chat/completions", path.get());
        assertTrue(auth.get().equals("Bearer test-key"));
        assertTrue(body.get().contains("\"stream\":true"));
        assertTrue(body.get().contains("\"model\":\"test-model\""));
        assertFalse(body.get().contains("test-key"));
    }

    @Test
    public void openAiCompatibleSupportsNonStreamingJson() {
        contentType = "application/json";
        response = "{\"choices\":[{\"message\":{\"content\":\"Hi there\"}}]}";
        Collector c = new Collector();
        new OpenAiCompatibleProvider().stream(config("openai"), request(), new AtomicBoolean(false), c);
        assertNull(c.error.get());
        assertTrue(c.complete);
        assertEquals("Hi there", c.text.toString());
        assertEquals("Hi there", c.deltas.toString());
    }

    @Test
    public void anthropicStreamsContentBlockDeltas() {
        response = "event: content_block_delta\ndata: {\"type\":\"content_block_delta\",\"delta\":{\"type\":\"text_delta\",\"text\":\"Bon\"}}\n\n"
                + "event: content_block_delta\ndata: {\"type\":\"content_block_delta\",\"delta\":{\"type\":\"text_delta\",\"text\":\"jour\"}}\n\n"
                + "event: message_stop\ndata: {\"type\":\"message_stop\"}\n\n";
        Collector c = new Collector();
        new AnthropicProvider().stream(config("anthropic"), request(), new AtomicBoolean(false), c);
        assertNull(c.error.get());
        assertTrue(c.complete);
        assertEquals("Bonjour", c.text.toString());
        assertEquals("/v1/messages", path.get());
        assertEquals("test-key", extraHeader.get());
        assertTrue(body.get().contains("\"system\":\"be brief\""));
        assertFalse(body.get().contains("\"role\":\"system\""));
    }

    @Test
    public void anthropicBaseUrlEndingInV1BuildsCorrectPath() {
        AiConfig cfg = config("anthropic");
        cfg.baseUrl = "http://127.0.0.1:" + port + "/v1";
        response = "data: {\"type\":\"content_block_delta\",\"delta\":{\"text\":\"ok\"}}\n\n";
        Collector c = new Collector();
        new AnthropicProvider().stream(cfg, request(), new AtomicBoolean(false), c);
        assertEquals("/v1/messages", path.get());
        assertEquals("ok", c.text.toString());
    }

    @Test
    public void geminiStreamsCandidateParts() {
        response = "data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Ha\"}]}}]}\n\n"
                + "data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"lo\"}]}}]}\n\n";
        Collector c = new Collector();
        AiConfig cfg = config("gemini");
        cfg.baseUrl = "http://127.0.0.1:" + port + "/v1beta";
        new GeminiProvider().stream(cfg, request(), new AtomicBoolean(false), c);
        assertNull(c.error.get());
        assertTrue(c.complete);
        assertEquals("Halo", c.text.toString());
        assertEquals("/v1beta/models/test-model:streamGenerateContent?alt=sse&key=test-key", path.get());
        assertTrue(body.get().contains("\"systemInstruction\""));
        assertTrue(body.get().contains("\"role\":\"user\""));
        assertTrue(body.get().contains("\"maxOutputTokens\":100"));
    }

    @Test
    public void providerHttpErrorsAreSurfacedWithoutKeys() {
        status = 401;
        contentType = "application/json";
        response = "{\"error\":{\"message\":\"Incorrect API key provided\"}}";
        Collector c = new Collector();
        new OpenAiCompatibleProvider().stream(config("openai"), request(), new AtomicBoolean(false), c);
        assertNotNull(c.error.get());
        assertTrue(c.error.get(), c.error.get().contains("Incorrect API key provided"));
        assertFalse(c.error.get().contains("test-key"));
        assertFalse(c.complete);
    }

    @Test
    public void geminiBlockedPromptIsReported() {
        response = "data: {\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}\n\n";
        Collector c = new Collector();
        AiConfig cfg = config("gemini");
        cfg.baseUrl = "http://127.0.0.1:" + port + "/v1beta";
        new GeminiProvider().stream(cfg, request(), new AtomicBoolean(false), c);
        assertNotNull(c.error.get());
        assertTrue(c.error.get().contains("SAFETY"));
    }

    @Test
    public void defaultsAndFactoryCoverThreeProviders() {
        assertEquals("gpt-4o-mini", AiConfig.defaultModel(AiConfig.PROVIDER_OPENAI));
        assertTrue(AiConfig.defaultModel(AiConfig.PROVIDER_ANTHROPIC).startsWith("claude"));
        assertTrue(AiConfig.defaultModel(AiConfig.PROVIDER_GEMINI).startsWith("gemini"));
        assertTrue(AiProviders.create(AiConfig.PROVIDER_OPENAI) instanceof OpenAiCompatibleProvider);
        assertTrue(AiProviders.create(AiConfig.PROVIDER_ANTHROPIC) instanceof AnthropicProvider);
        assertTrue(AiProviders.create(AiConfig.PROVIDER_GEMINI) instanceof GeminiProvider);
    }
}
