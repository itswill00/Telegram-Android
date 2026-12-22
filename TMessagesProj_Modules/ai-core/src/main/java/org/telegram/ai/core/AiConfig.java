/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai.core;

public final class AiConfig {
    public static final String PROVIDER_OPENAI = "openai";
    public static final String PROVIDER_ANTHROPIC = "anthropic";
    public static final String PROVIDER_GEMINI = "gemini";

    public String provider = PROVIDER_OPENAI;
    public String apiKey = "";
    public String model = "";
    public String baseUrl = "";
    public int maxTokens = 1200;
    public double temperature = 0.7;

    public static String defaultModel(String provider) {
        if (PROVIDER_ANTHROPIC.equals(provider)) {
            return "claude-3-5-haiku-latest";
        }
        if (PROVIDER_GEMINI.equals(provider)) {
            return "gemini-2.0-flash";
        }
        return "gpt-4o-mini";
    }

    public static String defaultBaseUrl(String provider) {
        if (PROVIDER_ANTHROPIC.equals(provider)) {
            return "https://api.anthropic.com";
        }
        if (PROVIDER_GEMINI.equals(provider)) {
            return "https://generativelanguage.googleapis.com/v1beta";
        }
        return "https://api.openai.com/v1";
    }

    public static String providerLabel(String provider) {
        if (PROVIDER_ANTHROPIC.equals(provider)) {
            return "Anthropic";
        }
        if (PROVIDER_GEMINI.equals(provider)) {
            return "Google Gemini";
        }
        return "OpenAI-compatible";
    }
}
