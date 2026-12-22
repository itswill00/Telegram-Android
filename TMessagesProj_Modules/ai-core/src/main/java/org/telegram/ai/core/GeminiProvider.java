/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

public final class GeminiProvider implements AiProvider {
    @Override
    public void stream(AiConfig config, AiRequest request, AtomicBoolean cancelled, AiEventListener listener) {
        String base = AiHttp.trimSlash(config.baseUrl == null || config.baseUrl.trim().isEmpty() ? AiConfig.defaultBaseUrl(AiConfig.PROVIDER_GEMINI) : config.baseUrl);
        String model = request.model == null ? "" : request.model;
        if (model.startsWith("models/")) {
            model = model.substring("models/".length());
        }
        String url = base + "/models/" + URLEncoder.encode(model, StandardCharsets.UTF_8) + ":streamGenerateContent?alt=sse&key=" + URLEncoder.encode(config.apiKey == null ? "" : config.apiKey, StandardCharsets.UTF_8);
        StringBuilder system = new StringBuilder();
        JsonArray contents = new JsonArray();
        for (AiMessage m : request.messages) {
            if ("system".equals(m.role)) {
                if (system.length() > 0) {
                    system.append("\n\n");
                }
                system.append(m.content == null ? "" : m.content);
                continue;
            }
            JsonObject item = new JsonObject();
            item.addProperty("role", "assistant".equals(m.role) ? "model" : "user");
            JsonArray parts = new JsonArray();
            JsonObject part = new JsonObject();
            part.addProperty("text", m.content == null ? "" : m.content);
            parts.add(part);
            item.add("parts", parts);
            contents.add(item);
        }
        if (contents.size() == 0) {
            JsonObject item = new JsonObject();
            item.addProperty("role", "user");
            JsonArray parts = new JsonArray();
            JsonObject part = new JsonObject();
            part.addProperty("text", "Hello");
            parts.add(part);
            item.add("parts", parts);
            contents.add(item);
        }
        JsonObject body = new JsonObject();
        body.add("contents", contents);
        if (system.length() > 0) {
            JsonObject sys = new JsonObject();
            JsonArray parts = new JsonArray();
            JsonObject part = new JsonObject();
            part.addProperty("text", system.toString());
            parts.add(part);
            sys.add("parts", parts);
            body.add("systemInstruction", sys);
        }
        JsonObject generation = new JsonObject();
        generation.addProperty("temperature", Math.max(0.0, Math.min(2.0, request.temperature)));
        generation.addProperty("maxOutputTokens", Math.max(1, request.maxTokens));
        body.add("generationConfig", generation);
        AiHttp.postSse(url, null, body, "Gemini request failed", cancelled, listener, (data, full) -> {
            JsonElement parsed = JsonParser.parseString(data);
            if (parsed.isJsonArray()) {
                for (JsonElement element : parsed.getAsJsonArray()) {
                    consume(element, full, listener);
                }
                return true;
            }
            consume(parsed, full, listener);
            return false;
        });
    }

    private static void consume(JsonElement element, StringBuilder full, AiEventListener listener) {
        if (element == null || !element.isJsonObject()) {
            return;
        }
        JsonObject root = element.getAsJsonObject();
        if (root.has("error")) {
            throw new IllegalStateException(AiHttp.extractError(root.toString(), "Gemini returned an error"));
        }
        if (root.has("promptFeedback") && root.get("promptFeedback").isJsonObject()) {
            JsonObject feedback = root.getAsJsonObject("promptFeedback");
            if (feedback.has("blockReason") && feedback.get("blockReason").isJsonPrimitive()) {
                throw new IllegalStateException("Gemini blocked the prompt: " + feedback.get("blockReason").getAsString());
            }
        }
        if (!root.has("candidates") || !root.get("candidates").isJsonArray()) {
            return;
        }
        for (JsonElement candidateEl : root.getAsJsonArray("candidates")) {
            if (!candidateEl.isJsonObject()) {
                continue;
            }
            JsonObject candidate = candidateEl.getAsJsonObject();
            if (!candidate.has("content") || !candidate.get("content").isJsonObject()) {
                continue;
            }
            JsonObject content = candidate.getAsJsonObject("content");
            if (!content.has("parts") || !content.get("parts").isJsonArray()) {
                continue;
            }
            for (JsonElement partEl : content.getAsJsonArray("parts")) {
                if (partEl.isJsonObject() && partEl.getAsJsonObject().has("text") && partEl.getAsJsonObject().get("text").isJsonPrimitive()) {
                    String text = partEl.getAsJsonObject().get("text").getAsString();
                    if (!text.isEmpty()) {
                        full.append(text);
                        listener.onDelta(text);
                    }
                }
            }
        }
    }
}
