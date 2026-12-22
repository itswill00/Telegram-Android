/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.mcp.ActivityLogStore;
import org.telegram.mcp.McpRuntime;
import org.telegram.mcp.core.ActivityRecord;

import java.util.List;

public final class McpLogActivity extends Activity {
    private McpRuntime runtime;
    private TextView countView;
    private TextView logView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        runtime = McpRuntime.get(this);
        setContentView(buildContent());
        refresh();
    }

    private ViewGroup buildContent() {
        int pad = dp(16);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(0xFF0B1220);

        TextView title = new TextView(this);
        title.setText("MCP activity log");
        title.setTextSize(24);
        title.setTextColor(0xFFFFFFFF);
        root.addView(title);

        countView = new TextView(this);
        countView.setTextSize(13);
        countView.setTextColor(0xFF94A3B8);
        countView.setPadding(0, dp(4), 0, dp(8));
        root.addView(countView);

        TextView note = new TextView(this);
        note.setText("Every tool call is recorded: time, tool, chat ID, summary, result, duration, approval outcome. Message text and tokens are never stored here.");
        note.setTextSize(12);
        note.setTextColor(0xFFFDE68A);
        root.addView(note);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        Button refresh = new Button(this);
        refresh.setText("Refresh");
        refresh.setAllCaps(false);
        refresh.setOnClickListener(v -> refresh());
        buttons.addView(refresh, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button clear = new Button(this);
        clear.setText("Clear log");
        clear.setAllCaps(false);
        clear.setOnClickListener(v -> confirmClear());
        buttons.addView(clear, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(buttons);

        ScrollView scroll = new ScrollView(this);
        logView = new TextView(this);
        logView.setTypeface(android.graphics.Typeface.MONOSPACE);
        logView.setTextSize(12);
        logView.setTextColor(0xFFE5E7EB);
        logView.setTextIsSelectable(true);
        logView.setPadding(dp(8), dp(8), dp(8), dp(8));
        logView.setBackgroundColor(0xFF111827);
        scroll.addView(logView);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private void refresh() {
        List<ActivityRecord> records = runtime.getActivityLog().readAll();
        countView.setText(records.size() + " entries (newest first, max 500)");
        if (records.isEmpty()) {
            logView.setText("No tool calls yet.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = records.size() - 1; i >= 0; i--) {
            ActivityRecord r = records.get(i);
            sb.append(ActivityLogStore.formatTime(r.timestampMs)).append("  ")
                    .append(r.ok ? "OK   " : "ERROR").append("  ");
            if (r.tool != null) {
                sb.append(r.tool);
            }
            if (r.chatId != 0) {
                sb.append("  chat=").append(r.chatId);
            }
            sb.append("  ").append(r.durationMs).append("ms");
            if (r.summary != null && !r.summary.isEmpty()) {
                sb.append("  ").append(r.summary);
            }
            if (r.approval != null && !r.approval.isEmpty()) {
                sb.append("  approval=").append(r.approval);
            }
            if (!r.ok && r.error != null && !r.error.isEmpty()) {
                sb.append("  error=").append(r.error);
            }
            sb.append('\n');
        }
        logView.setText(sb.toString());
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("Clear activity log?")
                .setMessage("This removes the local audit history of MCP tool calls.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear", (dialog, which) -> {
                    runtime.getActivityLog().clear();
                    Toast.makeText(this, "Activity log cleared", Toast.LENGTH_SHORT).show();
                    refresh();
                })
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
