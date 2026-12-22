/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class ExposedChatsStore {
    private final SharedPreferences prefs;

    public ExposedChatsStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(McpConstants.PREFS, Context.MODE_PRIVATE);
    }

    private static String key(int account) {
        return "exposed_chats_" + account;
    }

    public synchronized Set<Long> getExposed(int account) {
        Set<String> raw = prefs.getStringSet(key(account), Collections.emptySet());
        Set<Long> result = new HashSet<>();
        if (raw != null) {
            for (String item : raw) {
                try {
                    result.add(Long.parseLong(item));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return result;
    }

    public synchronized boolean isExposed(int account, long chatId) {
        return getExposed(account).contains(chatId);
    }

    public synchronized void setExposed(int account, long chatId, boolean exposed) {
        Set<Long> current = getExposed(account);
        if (exposed) {
            current.add(chatId);
        } else {
            current.remove(chatId);
        }
        Set<String> raw = new HashSet<>();
        for (Long id : current) {
            raw.add(Long.toString(id));
        }
        prefs.edit().putStringSet(key(account), raw).commit();
    }

    public synchronized void clear(int account) {
        prefs.edit().remove(key(account)).commit();
    }
}
