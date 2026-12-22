/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/** OpenAI Chat Completions compatible client (OpenAI, OpenRouter, Groq, DeepSeek, Ollama, LM Studio...). */
public final class OpenAiCompatibleProvider implements AiProvider {
    @Override
    public void stream(AiConfig config, AiRequest request, AtomicBoolean cancelled, AiEventListener listener) {
        String base = AiHttp.trimSlash(config.baseUrl == null || config.baseUrl.trim().isEmpty() ? AiConfig.defaultBaseUrl(AiConfig.PROVIDER_OPENAI) : config.baseUrl);
        String url = base.endsWith("/chat/completions") ? base : base + "/chat/completions";
        JsonObject body = new JsonObject();
        body.addProperty("model", request.model);
        body.addProperty("stream", true);
        body.addProperty("max_tokens", Math.max(1, request.maxTokens));
        body.addProperty("temperature", Math.max(0.0, Math.min(2.0, request.temperature)));
        JsonArray messages = new JsonArray();
        for (AiMessage m : request.messages) {
            JsonObject item = new JsonObject();
            item.addProperty("role", m.role);
            item.addProperty("content", m.content == null ? "" : m.content);
            messages.add(item);
        }
        body.add("messages", messages);
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Authorization", "Bearer " + config.apiKey);
        AiHttp.postSse(url, headers, body, "OpenAI-compatible request failed", cancelled, listener, (data, full) -> {
            JsonElement parsed = JsonParser.parseString(data);
            if (!parsed.isJsonObject()) {
                return false;
            }
            JsonObject root = parsed.getAsJsonObject();
            if (root.has("error")) {
                throw new IllegalStateException(AiHttp.extractError(data, "Provider returned an error"));
            }
            // Non-streaming JSON fallback.
            if (root.has("choices") && root.getAsJsonArray("choices").size() > 0) {
                JsonObject choice = root.getAsJsonArray("choices").get(0).getAsJsonObject();
                if (choice.has("delta") && choice.get("delta").isJsonObject()) {
                    JsonObject delta = choice.getAsJsonObject("delta");
                    if (delta.has("content") && delta.get("content").isJsonPrimitive()) {
                        String text = delta.get("content").getAsString();
                        if (!text.isEmpty()) {
                            append(full, text);
                            listener.onDelta(text);
                        }
                    }
                } else if (choice.has("message") && choice.get("message").isJsonObject()) {
                    JsonObject message = choice.getAsJsonObject("message");
                    if (message.has("content") && message.get("content").isJsonPrimitive()) {
                        String text = message.get("content").getAsString();
                        if (!text.isEmpty()) {
                            append(full, text);
                            listener.onDelta(text);
                        }
                    }
                }
            }
            return false;
        });
    }

    static void append(StringBuilder full, String text) {
        full.append(text);
    }
}
