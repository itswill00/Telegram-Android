/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai.ui;

import android.content.Context;
import android.view.View;

import org.telegram.ai.AiRuntime;
import org.telegram.mcp.McpRuntime;
import org.telegram.mcp.TelegramMcpBackend;
import org.telegram.mcp.core.ChatInfo;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.List;

/** Pick one already-exposed chat as the assistant context. Nothing outside this list can be used. */
public final class AiSelectChatFragment extends UniversalFragment {
    private static final int ID_NONE = -1;
    private static final int ID_BASE = 1000;
    private AiRuntime aiRuntime;
    private McpRuntime mcpRuntime;
    private int account;
    private List<ChatInfo> chats = new ArrayList<>();
    private String loadError;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public boolean onFragmentCreate() {
        aiRuntime = AiRuntime.get(ApplicationLoader.applicationContext);
        mcpRuntime = McpRuntime.get(ApplicationLoader.applicationContext);
        int stored = mcpRuntime.getConfig().getAccount();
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
        return "Assistant Context";
    }

    private void loadChats() {
        loadError = null;
        chats = new ArrayList<>();
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || UserConfig.getInstance(account).getClientUserId() == 0) {
            loadError = "Log in to Telegram first.";
            return;
        }
        try {
            chats = new TelegramMcpBackend(mcpRuntime, account).listChats(100);
        } catch (Exception e) {
            loadError = e.getMessage() == null ? "Unable to load exposed chats." : e.getMessage();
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
        long selected = aiRuntime.getConfig().getContextChatId(account);
        items.add(UItem.asHeader("MCGram Assistant · Context"));
        items.add(UItem.asShadow("Hanya chat yang sudah kamu expose di MCP Server yang bisa dipakai sebagai konteks asisten. Default: tanpa chat."));
        if (loadError != null) {
            items.add(UItem.asShadow(loadError));
            return;
        }
        items.add(UItem.asRadio(ID_NONE, "No chat selected").setChecked(selected == 0));
        for (int i = 0; i < chats.size(); i++) {
            ChatInfo chat = chats.get(i);
            String type = "saved".equals(chat.type) ? "Saved Messages" : chat.type;
            String title = chat.title == null || chat.title.isEmpty() ? "Unnamed chat" : chat.title;
            items.add(UItem.asRadio(ID_BASE + i, title, type).setChecked(selected == chat.id));
        }
        if (chats.isEmpty()) {
            items.add(UItem.asShadow("Belum ada chat yang di-expose. Buka MCP Server → Exposed chats terlebih dahulu."));
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_NONE) {
            aiRuntime.getConfig().setContextChat(account, 0L, "");
            finishFragment();
            return;
        }
        int index = item.id - ID_BASE;
        if (index < 0 || index >= chats.size()) {
            return;
        }
        ChatInfo chat = chats.get(index);
        aiRuntime.getConfig().setContextChat(account, chat.id, chat.title == null ? "" : chat.title);
        finishFragment();
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
