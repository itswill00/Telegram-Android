/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.ai.core.AiConfig;

public final class AiConfigStore {
    private static final String PREFS = "mcgram_ai_prefs";
    private final SharedPreferences prefs;

    public AiConfigStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public String getProvider() {
        String value = prefs.getString("provider", AiConfig.PROVIDER_OPENAI);
        if (!AiConfig.PROVIDER_ANTHROPIC.equals(value) && !AiConfig.PROVIDER_GEMINI.equals(value)) {
            return AiConfig.PROVIDER_OPENAI;
        }
        return value;
    }

    public void setProvider(String provider) {
        prefs.edit().putString("provider", provider).apply();
    }

    public String getModel(String provider) {
        String value = prefs.getString("model_" + provider, "");
        return value == null || value.trim().isEmpty() ? AiConfig.defaultModel(provider) : value;
    }

    public void setModel(String provider, String model) {
        prefs.edit().putString("model_" + provider, model == null ? "" : model.trim()).apply();
    }

    public String getBaseUrl(String provider) {
        String value = prefs.getString("base_url_" + provider, "");
        return value == null || value.trim().isEmpty() ? AiConfig.defaultBaseUrl(provider) : value.trim();
    }

    public void setBaseUrl(String provider, String baseUrl) {
        prefs.edit().putString("base_url_" + provider, baseUrl == null ? "" : baseUrl.trim()).apply();
    }

    public long getContextChatId(int account) {
        return prefs.getLong("context_chat_" + account, 0L);
    }

    public String getContextChatTitle(int account) {
        return prefs.getString("context_chat_title_" + account, "");
    }

    public void setContextChat(int account, long chatId, String title) {
        prefs.edit().putLong("context_chat_" + account, chatId).putString("context_chat_title_" + account, title == null ? "" : title).apply();
    }

    public boolean hasKey(String provider) {
        String value = prefs.getString("api_key_" + provider, null);
        return value != null && !value.isEmpty();
    }
}
