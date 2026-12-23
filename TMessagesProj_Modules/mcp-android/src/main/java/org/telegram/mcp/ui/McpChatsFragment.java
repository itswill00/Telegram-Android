/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.ui;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.widget.Toast;

import org.telegram.mcp.ExposedChatsStore;
import org.telegram.mcp.McpRuntime;
import org.telegram.mcp.TelegramMcpBackend;
import org.telegram.mcp.core.ChatInfo;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.List;

/** Native Telegram-style chat exposure allowlist. */
public final class McpChatsFragment extends UniversalFragment {
    private static final int ID_CLEAR = -100;

    private McpRuntime runtime;
    private int account;
    private List<ChatInfo> chats = new ArrayList<>();
    private String loadError;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public boolean onFragmentCreate() {
        runtime = McpRuntime.get(ApplicationLoader.applicationContext);
        int stored = runtime.getConfig().getAccount();
        account = stored >= 0 && stored < UserConfig.MAX_ACCOUNT_COUNT ? stored : currentAccount;
        loadChats();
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
        return "Exposed chats";
    }

    private void loadChats() {
        loadError = null;
        chats = new ArrayList<>();
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || UserConfig.getInstance(account).getClientUserId() == 0) {
            loadError = "Log in to Telegram first.";
            return;
        }
        try {
            chats = new TelegramMcpBackend(runtime, account).listSelectableChats();
        } catch (Exception e) {
            loadError = e.getMessage() == null ? "Unable to load chats." : e.getMessage();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        loadChats();
        if (listView != null) {
            listView.adapter.update(false);
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader("MCGram MCP · Exposure"));
        items.add(UItem.asShadow("No chats are exposed by default. Only checked chats can be read, drafted into, or (after phone approval) sent to by MCP. Secret chats, service chat 777000, login codes, and session data are never listed or exposed. Expose only chats whose participants have consented."));
        if (loadError != null) {
            items.add(UItem.asShadow(loadError));
            return;
        }
        if (chats.isEmpty()) {
            items.add(UItem.asShadow("No eligible chats found on this account."));
            return;
        }

        ExposedChatsStore store = runtime.getExposedChats();
        items.add(UItem.asHeader("Chats"));
        for (int i = 0; i < chats.size(); i++) {
            ChatInfo chat = chats.get(i);
            String type = "saved".equals(chat.type) ? "Saved Messages" : chat.type;
            String title = chat.title == null || chat.title.isEmpty() ? "Unnamed chat" : chat.title;
            StringBuilder sub = new StringBuilder(type);
            if (chat.username != null && !chat.username.isEmpty()) {
                sub.append(" · @").append(chat.username);
            }
            if (chat.unread_count > 0) {
                sub.append(" · ").append(chat.unread_count).append(" unread");
            }
            items.add(UItem.asButtonCheck(i, title, sub.toString()).setChecked(store.isExposed(account, chat.id)));
        }

        UItem clear = UItem.asButton(ID_CLEAR, "Expose none");
        clear.red = true;
        items.add(clear);
        items.add(UItem.asShadow("Changes apply immediately. MCP tools can only access checked chats from this list."));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_CLEAR) {
            confirmClear();
            return;
        }
        if (item.id < 0 || item.id >= chats.size()) {
            return;
        }
        ChatInfo chat = chats.get(item.id);
        ExposedChatsStore store = runtime.getExposedChats();
        boolean next = !item.checked;
        store.setExposed(account, chat.id, next);
        item.checked = next;
        if (listView != null) {
            listView.adapter.update(true);
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private void confirmClear() {
        Activity activity = getParentActivity();
        if (activity == null) {
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle("Expose no chats?");
        builder.setMessage("All chats will be hidden from MCP tools until you enable them again.");
        builder.setNegativeButton("Cancel", null);
        builder.setPositiveButton("Expose none", (dialog, which) -> {
            runtime.getExposedChats().clear(account);
            Toast.makeText(activity, "No chats exposed", Toast.LENGTH_SHORT).show();
            if (listView != null) {
                listView.adapter.update(true);
            }
        });
        builder.show();
    }
}
