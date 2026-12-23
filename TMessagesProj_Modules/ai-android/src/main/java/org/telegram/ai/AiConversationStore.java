/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai;

import android.content.Context;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Local-only assistant history. No message body is written to the MCP activity log. */
public final class AiConversationStore {
    private static final int MAX_STORED = 80;
    private static final Gson GSON = new Gson();
    private static final Type LIST_TYPE = new TypeToken<List<StoredMessage>>() { }.getType();
    private final File file;

    public static final int ACTION_NONE = -99;
    public static final int ACTION_SUMMARIZE = 0;
    public static final int ACTION_DRAFT = 1;
    public static final int ACTION_CATCHUP = 2;

    public static final class StoredMessage {
        public String role;
        public String content;
        public long draftChatId;
        public int actionKind = ACTION_NONE;
        public long actionChatId;

        public StoredMessage() {
        }

        public StoredMessage(String role, String content, long draftChatId) {
            this.role = role;
            this.content = content;
            this.draftChatId = draftChatId;
        }

        public StoredMessage(String role, String content, long draftChatId, int actionKind, long actionChatId) {
            this.role = role;
            this.content = content;
            this.draftChatId = draftChatId;
            this.actionKind = actionKind;
            this.actionChatId = actionChatId;
        }
    }

    public AiConversationStore(Context context) {
        // noBackupFilesDir keeps assistant history out of Android Auto Backup / cloud backups.
        this.file = new File(context.getNoBackupFilesDir(), "mcgram_ai_conversation.json");
    }

    public synchronized List<StoredMessage> load() {
        if (!file.exists()) {
            return new ArrayList<>();
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            List<StoredMessage> parsed = GSON.fromJson(reader, LIST_TYPE);
            return parsed == null ? new ArrayList<>() : parsed;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public synchronized void save(List<StoredMessage> messages) {
        List<StoredMessage> copy = new ArrayList<>(messages);
        while (copy.size() > MAX_STORED) {
            copy.remove(0);
        }
        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file, false), StandardCharsets.UTF_8))) {
            GSON.toJson(copy, LIST_TYPE, writer);
        } catch (Exception ignored) {
        }
    }

    public synchronized void clear() {
        if (file.exists()) {
            // Best-effort overwrite before delete; message history is not retained after Clear.
            try (FileOutputStream out = new FileOutputStream(file, false)) {
                out.write("[]".getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) {
            }
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }
}
