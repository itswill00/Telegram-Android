/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

import fi.iki.elonen.NanoHTTPD;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Streamable HTTP adapter over NanoHTTPD; binds only the hostname passed by the owner. */
public final class McpHttpServer extends NanoHTTPD {
    private final McpServer server;

    public McpHttpServer(String hostname, int port, McpServer server) {
        super(hostname, port);
        this.server = server;
    }

    @Override
    public Response serve(IHTTPSession session) {
        Map<String, String> headers = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : session.getHeaders().entrySet()) {
            if (entry.getKey() != null) {
                headers.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue());
            }
        }
        String method = session.getMethod() == null ? "" : session.getMethod().name();
        byte[] body = new byte[0];
        if ("POST".equalsIgnoreCase(method)) {
            String contentLengthHeader = headers.get("content-length");
            long contentLength = parseContentLength(contentLengthHeader);
            if (contentLength > server.maxBodyBytes()) {
                return toResponse(rpcError(413, "Request body too large"));
            }
            try {
                if (contentLength >= 0) {
                    body = readExact(session.getInputStream(), (int) contentLength);
                } else {
                    Map<String, String> files = new HashMap<>();
                    session.parseBody(files);
                    String raw = files.get("postData");
                    if (raw != null) {
                        body = raw.getBytes(StandardCharsets.UTF_8);
                    }
                }
            } catch (Exception e) {
                return toResponse(rpcError(400, "Unable to read request body"));
            }
            if (body.length > server.maxBodyBytes()) {
                return toResponse(rpcError(413, "Request body too large"));
            }
        }
        HttpRequestData request = new HttpRequestData(method, session.getUri(), headers, body);
        try {
            return toResponse(server.handle(request));
        } catch (Throwable t) {
            return toResponse(rpcError(500, "Internal server error"));
        }
    }

    private static HttpResponseData rpcError(int status, String message) {
        return HttpResponseData.text(status, message);
    }

    private static long parseContentLength(String value) {
        if (value == null) {
            return -1;
        }
        try {
            long parsed = Long.parseLong(value.trim());
            return parsed >= 0 ? parsed : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static byte[] readExact(InputStream input, int length) throws IOException {
        if (length == 0) {
            return new byte[0];
        }
        byte[] buffer = new byte[length];
        int offset = 0;
        while (offset < length) {
            int read = input.read(buffer, offset, length - offset);
            if (read < 0) {
                break;
            }
            offset += read;
        }
        if (offset == length) {
            return buffer;
        }
        byte[] shortened = new byte[offset];
        System.arraycopy(buffer, 0, shortened, 0, offset);
        return shortened;
    }

    private static Response toResponse(HttpResponseData data) {
        String contentType = data.headers.get("Content-Type");
        if (contentType == null) {
            contentType = "application/octet-stream";
        }
        Response response = newFixedLengthResponse(new Status(data.status), contentType,
                new ByteArrayInputStream(data.body), data.body.length);
        for (Map.Entry<String, String> entry : data.headers.entrySet()) {
            if (!"Content-Type".equalsIgnoreCase(entry.getKey())) {
                response.addHeader(entry.getKey(), entry.getValue());
            }
        }
        response.addHeader("X-Content-Type-Options", "nosniff");
        return response;
    }

    private static final class Status implements Response.IStatus {
        private final int code;

        Status(int code) {
            this.code = code;
        }

        @Override
        public String getDescription() {
            String reason;
            switch (code) {
                case 200: reason = "OK"; break;
                case 202: reason = "Accepted"; break;
                case 400: reason = "Bad Request"; break;
                case 401: reason = "Unauthorized"; break;
                case 403: reason = "Forbidden"; break;
                case 404: reason = "Not Found"; break;
                case 405: reason = "Method Not Allowed"; break;
                case 413: reason = "Payload Too Large"; break;
                case 415: reason = "Unsupported Media Type"; break;
                case 429: reason = "Too Many Requests"; break;
                case 500: reason = "Internal Server Error"; break;
                default: reason = "Status"; break;
            }
            return code + " " + reason;
        }

        @Override
        public int getRequestStatus() {
            return code;
        }
    }
}
