/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AnthropicProvider implements AiProvider {
    @Override
    public void stream(AiConfig config, AiRequest request, AtomicBoolean cancelled, AiEventListener listener) {
        String base = AiHttp.trimSlash(config.baseUrl == null || config.baseUrl.trim().isEmpty() ? AiConfig.defaultBaseUrl(AiConfig.PROVIDER_ANTHROPIC) : config.baseUrl);
        String url;
        if (base.endsWith("/v1/messages") || base.endsWith("/messages")) {
            url = base;
        } else if (base.endsWith("/v1")) {
            url = base + "/messages";
        } else {
            url = base + "/v1/messages";
        }
        StringBuilder system = new StringBuilder();
        List<AiMessage> chat = new ArrayList<>();
        for (AiMessage m : request.messages) {
            if ("system".equals(m.role)) {
                if (system.length() > 0) {
                    system.append("\n\n");
                }
                system.append(m.content == null ? "" : m.content);
            } else if ("user".equals(m.role) || "assistant".equals(m.role)) {
                chat.add(m);
            }
        }
        if (chat.isEmpty()) {
            chat.add(new AiMessage("user", "Hello"));
        }
        JsonObject body = new JsonObject();
        body.addProperty("model", request.model);
        body.addProperty("max_tokens", Math.max(1, request.maxTokens));
        body.addProperty("stream", true);
        body.addProperty("temperature", Math.max(0.0, Math.min(1.0, request.temperature)));
        if (system.length() > 0) {
            body.addProperty("system", system.toString());
        }
        JsonArray messages = new JsonArray();
        for (AiMessage m : chat) {
            JsonObject item = new JsonObject();
            item.addProperty("role", m.role);
            item.addProperty("content", m.content == null ? "" : m.content);
            messages.add(item);
        }
        body.add("messages", messages);
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-api-key", config.apiKey);
        headers.put("anthropic-version", "2023-06-01");
        AiHttp.postSse(url, headers, body, "Anthropic request failed", cancelled, listener, (data, full) -> {
            JsonElement parsed = JsonParser.parseString(data);
            if (!parsed.isJsonObject()) {
                return false;
            }
            JsonObject root = parsed.getAsJsonObject();
            String type = root.has("type") && root.get("type").isJsonPrimitive() ? root.get("type").getAsString() : "";
            if ("error".equals(type) || root.has("error")) {
                throw new IllegalStateException(AiHttp.extractError(data, "Anthropic returned an error"));
            }
            if ("content_block_delta".equals(type) && root.has("delta") && root.get("delta").isJsonObject()) {
                JsonObject delta = root.getAsJsonObject("delta");
                if (delta.has("text") && delta.get("text").isJsonPrimitive()) {
                    String text = delta.get("text").getAsString();
                    if (!text.isEmpty()) {
                        full.append(text);
                        listener.onDelta(text);
                    }
                }
            } else if ("message_stop".equals(type)) {
                return true;
            } else if (root.has("content") && root.get("content").isJsonArray()) {
                // Non-streaming fallback.
                for (JsonElement block : root.getAsJsonArray("content")) {
                    if (block.isJsonObject() && block.getAsJsonObject().has("text") && block.getAsJsonObject().get("text").isJsonPrimitive()) {
                        String text = block.getAsJsonObject().get("text").getAsString();
                        if (!text.isEmpty()) {
                            full.append(text);
                            listener.onDelta(text);
                        }
                    }
                }
            }
            return false;
        });
    }
}
