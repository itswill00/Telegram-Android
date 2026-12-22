/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class HttpRequestData {
    public final String method;
    public final String path;
    public final Map<String, String> headers;
    public final byte[] body;

    public HttpRequestData(String method, String path, Map<String, String> headers, byte[] body) {
        this.method = method == null ? "" : method;
        this.path = path == null ? "" : path;
        Map<String, String> normalized = new LinkedHashMap<>();
        if (headers != null) {
            for (Map.Entry<String, String> e : headers.entrySet()) {
                if (e.getKey() != null) {
                    normalized.put(e.getKey().toLowerCase(Locale.ROOT), e.getValue());
                }
            }
        }
        this.headers = Collections.unmodifiableMap(normalized);
        this.body = body == null ? new byte[0] : body;
    }

    public String header(String name) {
        return headers.get(name.toLowerCase(Locale.ROOT));
    }
}
