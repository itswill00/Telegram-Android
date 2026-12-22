/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai.core;

public final class AiProviders {
    private AiProviders() {
    }

    public static AiProvider create(String provider) {
        if (AiConfig.PROVIDER_ANTHROPIC.equals(provider)) {
            return new AnthropicProvider();
        }
        if (AiConfig.PROVIDER_GEMINI.equals(provider)) {
            return new GeminiProvider();
        }
        return new OpenAiCompatibleProvider();
    }
}
