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
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.mcp.ExposedChatsStore;
import org.telegram.mcp.McpConfigStore;
import org.telegram.mcp.McpRuntime;
import org.telegram.mcp.TelegramMcpBackend;
import org.telegram.mcp.core.ChatInfo;
import org.telegram.messenger.UserConfig;

import java.util.List;

public final class McpChatsActivity extends Activity {
    private McpRuntime runtime;
    private int account;
    private boolean binding;
    private TextView countView;
    private LinearLayout listContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        runtime = McpRuntime.get(this);
        McpConfigStore config = runtime.getConfig();
        account = config.getAccount();
        if (account < 0) {
            account = UserConfig.selectedAccount;
        }
        setContentView(buildContent());
        loadChats();
    }

    private ViewGroup buildContent() {
        int pad = dp(18);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF0B1220);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Exposed chats");
        title.setTextSize(24);
        title.setTextColor(0xFFFFFFFF);
        root.addView(title);

        TextView note = new TextView(this);
        note.setText("No chats are exposed by default. Only checked chats can be read, drafted into, or (after phone approval) sent to by MCP. Secret chats, service chat 777000, login codes, and session data are never listed or exposed. Expose only chats whose participants have consented.");
        note.setTextSize(13);
        note.setTextColor(0xFFFDE68A);
        note.setPadding(0, dp(8), 0, dp(10));
        root.addView(note);

        countView = new TextView(this);
        countView.setTextColor(0xFF2DD4BF);
        countView.setTextSize(14);
        root.addView(countView);

        Button clear = new Button(this);
        clear.setText("Expose none");
        clear.setAllCaps(false);
        clear.setOnClickListener(v -> confirmClear());
        root.addView(clear);

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(listContainer);
        return scroll;
    }

    private void loadChats() {
        listContainer.removeAllViews();
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || UserConfig.getInstance(account).getClientUserId() == 0) {
            countView.setText("No logged-in Telegram account. Open MCP settings after logging in.");
            return;
        }
        binding = true;
        List<ChatInfo> chats;
        try {
            chats = new TelegramMcpBackend(runtime, account).listSelectableChats();
        } catch (Exception e) {
            countView.setText("Unable to load chats: " + e.getMessage());
            binding = false;
            return;
        }
        ExposedChatsStore store = runtime.getExposedChats();
        countView.setText(chats.size() + " selectable chats. Tap to expose or hide. Changes apply immediately.");
        for (ChatInfo chat : chats) {
            CheckBox box = new CheckBox(this);
            String type = "saved".equals(chat.type) ? "Saved Messages" : chat.type;
            StringBuilder label = new StringBuilder();
            label.append(chat.title == null ? "Unnamed chat" : chat.title).append("  ·  ").append(type);
            if (chat.username != null && !chat.username.isEmpty()) {
                label.append("  ·  @").append(chat.username);
            }
            if (chat.unread_count > 0) {
                label.append("  ·  unread ").append(chat.unread_count);
            }
            box.setText(label.toString());
            box.setTextColor(0xFFE5E7EB);
            box.setTextSize(15);
            box.setChecked(store.isExposed(account, chat.id));
            box.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (!binding) {
                    store.setExposed(account, chat.id, isChecked);
                }
            });
            listContainer.addView(box);
        }
        binding = false;
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("Expose no chats?")
                .setMessage("All chats will be hidden from MCP tools until you enable them again.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Expose none", (dialog, which) -> {
                    runtime.getExposedChats().clear(account);
                    Toast.makeText(this, "No chats exposed", Toast.LENGTH_SHORT).show();
                    binding = true;
                    for (int i = 0; i < listContainer.getChildCount(); i++) {
                        if (listContainer.getChildAt(i) instanceof CheckBox) {
                            ((CheckBox) listContainer.getChildAt(i)).setChecked(false);
                        }
                    }
                    binding = false;
                })
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
