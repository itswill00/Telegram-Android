/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.ui;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.widget.Toast;

import org.telegram.mcp.ActivityLogStore;
import org.telegram.mcp.McpRuntime;
import org.telegram.mcp.core.ActivityRecord;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.List;

/** Native Telegram-style audit log of every MCP tool call. */
public final class McpLogFragment extends UniversalFragment {
    private static final int ID_CLEAR = -100;
    private static final int MAX_SHOWN = 100;
    private McpRuntime runtime;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public boolean onFragmentCreate() {
        runtime = McpRuntime.get(ApplicationLoader.applicationContext);
        return super.onFragmentCreate();
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    protected CharSequence getTitle() {
        return "MCGram MCP Activity";
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listView != null) {
            listView.adapter.update(false);
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        List<ActivityRecord> records = runtime.getActivityLog().readAll();
        items.add(UItem.asHeader("Tool calls"));
        items.add(UItem.asShadow("Every tool call is recorded: time, tool, chat ID, summary, result, duration, approval outcome. Message text and tokens are never stored here. Showing up to " + MAX_SHOWN + " newest entries of " + records.size() + "."));
        if (records.isEmpty()) {
            items.add(UItem.asShadow("No tool calls yet."));
            return;
        }
        int shown = 0;
        for (int i = records.size() - 1; i >= 0 && shown < MAX_SHOWN; i--, shown++) {
            ActivityRecord r = records.get(i);
            StringBuilder title = new StringBuilder();
            title.append(r.tool == null ? "unknown" : r.tool);
            title.append(r.ok ? " · OK" : " · ERROR");
            if (r.chatId != 0) {
                title.append(" · chat ").append(r.chatId);
            }
            if (r.summary != null && !r.summary.isEmpty()) {
                title.append(" · ").append(r.summary);
            }
            if (!r.ok && r.error != null && !r.error.isEmpty()) {
                title.append(" · ").append(r.error);
            }
            if (r.approval != null && !r.approval.isEmpty()) {
                title.append(" · approval ").append(r.approval);
            }
            title.append(" · ").append(r.durationMs).append(" ms");
            items.add(UItem.asButton(shown, title.toString(), ActivityLogStore.formatTime(r.timestampMs)));
        }
        UItem clear = UItem.asButton(ID_CLEAR, "Clear activity log");
        clear.red = true;
        items.add(clear);
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id != ID_CLEAR) {
            return;
        }
        Activity activity = getParentActivity();
        if (activity == null) {
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle("Clear activity log?");
        builder.setMessage("This removes the local audit history of MCP tool calls.");
        builder.setNegativeButton("Cancel", null);
        builder.setPositiveButton("Clear", (dialog, which) -> {
            runtime.getActivityLog().clear();
            Toast.makeText(activity, "Activity log cleared", Toast.LENGTH_SHORT).show();
            if (listView != null) {
                listView.adapter.update(true);
            }
        });
        builder.show();
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
