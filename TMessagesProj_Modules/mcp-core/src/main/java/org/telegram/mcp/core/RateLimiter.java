/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.core;

import java.util.ArrayDeque;
import java.util.concurrent.ConcurrentHashMap;

public final class RateLimiter {
    private final ConcurrentHashMap<String, ArrayDeque<Long>> windows = new ConcurrentHashMap<>();

    public boolean allow(String key, int limit, long windowMs, long nowMs) {
        if (limit <= 0) {
            return false;
        }
        ArrayDeque<Long> queue = windows.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (queue) {
            long cutoff = nowMs - windowMs;
            while (!queue.isEmpty() && queue.peekFirst() <= cutoff) {
                queue.removeFirst();
            }
            if (queue.size() >= limit) {
                return false;
            }
            queue.addLast(nowMs);
            return true;
        }
    }
}
