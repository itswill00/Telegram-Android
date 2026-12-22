/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

import com.google.gson.Gson;
import com.google.gson.JsonElement;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public final class HttpResponseData {
    private static final Gson GSON = new Gson();

    public final int status;
    public final Map<String, String> headers = new LinkedHashMap<>();
    public final byte[] body;

    public HttpResponseData(int status, String contentType, byte[] body) {
        this.status = status;
        if (contentType != null) {
            headers.put("Content-Type", contentType);
        }
        this.body = body == null ? new byte[0] : body;
    }

    public static HttpResponseData json(int status, JsonElement element) {
        return new HttpResponseData(status, "application/json; charset=utf-8", GSON.toJson(element).getBytes(StandardCharsets.UTF_8));
    }

    public static HttpResponseData empty(int status) {
        return new HttpResponseData(status, null, new byte[0]);
    }

    public static HttpResponseData text(int status, String text) {
        return new HttpResponseData(status, "text/plain; charset=utf-8", text.getBytes(StandardCharsets.UTF_8));
    }

    public HttpResponseData header(String name, String value) {
        headers.put(name, value);
        return this;
    }
}
