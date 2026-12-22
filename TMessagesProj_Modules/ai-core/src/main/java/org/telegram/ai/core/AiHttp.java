/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/** Minimal HTTPS + SSE client used by all BYOK providers. */
final class AiHttp {
    interface DataConsumer {
        /** @return true when the stream is logically complete. */
        boolean accept(String data, StringBuilder fullText) throws Exception;
    }

    private AiHttp() {
    }

    static String trimSlash(String value) {
        String result = value == null ? "" : value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    static void postSse(String url, Map<String, String> headers, JsonObject body, String defaultError, AtomicBoolean cancelled, AiEventListener listener, DataConsumer consumer) {
        HttpURLConnection connection = null;
        try {
            if (cancelled != null && cancelled.get()) {
                return;
            }
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(20_000);
            connection.setReadTimeout(120_000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "text/event-stream, application/json");
            if (headers != null) {
                for (Map.Entry<String, String> e : headers.entrySet()) {
                    connection.setRequestProperty(e.getKey(), e.getValue());
                }
            }
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(payload);
            }
            int code = connection.getResponseCode();
            InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            if (stream == null) {
                listener.onError(defaultError);
                return;
            }
            if (code >= 400) {
                String raw = new String(readAll(stream), StandardCharsets.UTF_8);
                listener.onError(extractError(raw, defaultError + " (HTTP " + code + ")"));
                return;
            }
            StringBuilder full = new StringBuilder();
            String contentType = connection.getContentType();
            boolean json = contentType != null && contentType.toLowerCase(java.util.Locale.ROOT).contains("application/json");
            if (json) {
                String raw = new String(readAll(stream), StandardCharsets.UTF_8);
                try {
                    consumer.accept(raw, full);
                } catch (Exception e) {
                    listener.onError(safeMessage(e, defaultError));
                    return;
                }
            } else {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while (!(cancelled != null && cancelled.get()) && (line = reader.readLine()) != null) {
                        String trimmed = line.trim();
                        if (!trimmed.startsWith("data:")) {
                            continue;
                        }
                        String data = trimmed.substring(5).trim();
                        if (data.isEmpty()) {
                            continue;
                        }
                        if ("[DONE]".equals(data)) {
                            break;
                        }
                        try {
                            if (consumer.accept(data, full)) {
                                break;
                            }
                        } catch (Exception e) {
                            listener.onError(safeMessage(e, defaultError));
                            return;
                        }
                    }
                }
            }
            if (cancelled == null || !cancelled.get()) {
                listener.onComplete(full.toString());
            }
        } catch (Exception e) {
            if (cancelled == null || !cancelled.get()) {
                listener.onError(safeMessage(e, defaultError));
            }
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String safeMessage(Exception e, String fallback) {
        String message = e.getMessage();
        if (message == null || message.trim().isEmpty()) {
            return fallback;
        }
        return redact(message.length() > 300 ? message.substring(0, 300) : message);
    }

    private static String redact(String message) {
        return message
                .replaceAll("(?i)([?&]key=)[^&\\s]+", "$1[REDACTED]")
                .replaceAll("(?i)(Bearer\\s+)\\S+", "$1[REDACTED]");
    }

    private static byte[] readAll(InputStream stream) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = stream.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    static String extractError(String raw, String fallback) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        try {
            JsonElement parsed = JsonParser.parseString(raw);
            if (parsed.isJsonObject()) {
                JsonObject root = parsed.getAsJsonObject();
                if (root.has("error")) {
                    JsonElement error = root.get("error");
                    if (error.isJsonObject() && error.getAsJsonObject().has("message")) {
                        return truncate(error.getAsJsonObject().get("message").getAsString());
                    }
                    if (error.isJsonPrimitive()) {
                        return truncate(error.getAsString());
                    }
                }
                if (root.has("message") && root.get("message").isJsonPrimitive()) {
                    return truncate(root.get("message").getAsString());
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private static String truncate(String value) {
        value = redact(value);
        return value.length() > 300 ? value.substring(0, 300) : value;
    }
}
