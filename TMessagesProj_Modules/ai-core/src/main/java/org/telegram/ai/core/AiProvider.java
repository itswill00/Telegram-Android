/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai.core;

import java.util.concurrent.atomic.AtomicBoolean;

public interface AiProvider {
    void stream(AiConfig config, AiRequest request, AtomicBoolean cancelled, AiEventListener listener);
}
