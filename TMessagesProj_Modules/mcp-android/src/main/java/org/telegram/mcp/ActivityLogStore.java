/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp;

import com.google.gson.Gson;

import org.telegram.mcp.core.ActivityRecord;
import org.telegram.mcp.core.ActivitySink;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class ActivityLogStore implements ActivitySink {
    private static final int MAX_ENTRIES = 500;
    private static final Gson GSON = new Gson();
    private final File file;

    public ActivityLogStore(File filesDir) {
        this.file = new File(filesDir, "mcp_activity.jsonl");
    }

    @Override
    public synchronized void record(ActivityRecord record) {
        List<ActivityRecord> records = readAll();
        records.add(record);
        while (records.size() > MAX_ENTRIES) {
            records.remove(0);
        }
        writeAll(records);
    }

    public synchronized List<ActivityRecord> readAll() {
        List<ActivityRecord> records = new ArrayList<>();
        if (!file.exists()) {
            return records;
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                try {
                    ActivityRecord r = GSON.fromJson(line, ActivityRecord.class);
                    if (r != null) {
                        records.add(r);
                    }
                } catch (Exception ignored) {
                }
            }
        } catch (Exception ignored) {
        }
        return records;
    }

    private void writeAll(List<ActivityRecord> records) {
        File tmp = new File(file.getParentFile(), "mcp_activity.jsonl.tmp");
        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(tmp), StandardCharsets.UTF_8))) {
            for (ActivityRecord r : records) {
                writer.write(GSON.toJson(r));
                writer.newLine();
            }
        } catch (Exception e) {
            return;
        }
        if (!tmp.renameTo(file)) {
            try (FileOutputStream out = new FileOutputStream(file, false);
                 BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
                for (ActivityRecord r : records) {
                    writer.write(GSON.toJson(r));
                    writer.newLine();
                }
            } catch (Exception ignored) {
            }
        }
    }

    public synchronized void clear() {
        // Keep an audit trail; only an explicit UI action calls this.
        try {
            if (file.exists()) {
                file.delete();
            }
        } catch (Exception ignored) {
        }
    }

    public static String formatTime(long timestampMs) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date(timestampMs));
    }
}
