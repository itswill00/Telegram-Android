/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai;

import android.content.Context;

public final class AiRuntime {
    private static volatile AiRuntime instance;
    private final Context context;
    private final AiConfigStore config;
    private final AiKeyStore keys;
    private final AiConversationStore conversation;

    private AiRuntime(Context context) {
        this.context = context.getApplicationContext();
        this.config = new AiConfigStore(this.context);
        this.keys = new AiKeyStore(this.context);
        this.conversation = new AiConversationStore(this.context);
    }

    public static AiRuntime get(Context context) {
        AiRuntime local = instance;
        if (local == null) {
            synchronized (AiRuntime.class) {
                local = instance;
                if (local == null) {
                    local = new AiRuntime(context);
                    instance = local;
                }
            }
        }
        return local;
    }

    public Context getContext() {
        return context;
    }

    public AiConfigStore getConfig() {
        return config;
    }

    public AiKeyStore getKeys() {
        return keys;
    }

    public AiConversationStore getConversation() {
        return conversation;
    }
}
