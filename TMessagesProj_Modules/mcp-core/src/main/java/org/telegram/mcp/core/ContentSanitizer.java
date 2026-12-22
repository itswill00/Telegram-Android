/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Pattern;

public final class ContentSanitizer {
    private static final Pattern LOGIN_CODE = Pattern.compile(
            "(?i)((?:login|log\\s*in|verification|confirmation|auth(?:entication)?)\\s+code[^0-9]{0,12})\\d{3,8}");
    private static final Pattern CODE_WORD = Pattern.compile("(?i)(\\bcode\\b[^0-9]{0,6})\\d{5,8}");

    private ContentSanitizer() {
    }

    /** Removes login/verification codes before message text can leave the app through a tool result. */
    public static String redactLoginCodes(String text) {
        if (text == null) {
            return null;
        }
        String sanitized = LOGIN_CODE.matcher(text).replaceAll("$1[REDACTED]");
        return CODE_WORD.matcher(sanitized).replaceAll("$1[REDACTED]");
    }

    public static String sha256Prefix(String text, int hexChars) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((text == null ? "" : text).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format(Locale.ROOT, "%02x", b));
                if (sb.length() >= hexChars) {
                    break;
                }
            }
            return sb.substring(0, Math.min(hexChars, sb.length()));
        } catch (Exception e) {
            return "unavailable";
        }
    }
}
