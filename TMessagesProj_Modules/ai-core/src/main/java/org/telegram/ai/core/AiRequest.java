/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai.core;

import java.util.ArrayList;
import java.util.List;

public final class AiRequest {
    public String model;
    public ArrayList<AiMessage> messages = new ArrayList<>();
    public int maxTokens = 1200;
    public double temperature = 0.7;

    public AiRequest() {
    }

    public AiRequest(String model, List<AiMessage> messages, int maxTokens, double temperature) {
        this.model = model;
        if (messages != null) {
            this.messages.addAll(messages);
        }
        this.maxTokens = maxTokens;
        this.temperature = temperature;
    }
}
