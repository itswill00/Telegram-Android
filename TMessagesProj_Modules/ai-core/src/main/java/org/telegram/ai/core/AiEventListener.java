/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai.core;

/** Callbacks are delivered on the provider's calling thread; Android wraps them onto the main thread. */
public interface AiEventListener {
    void onDelta(String delta);

    void onComplete(String fullText);

    void onError(String message);
}
