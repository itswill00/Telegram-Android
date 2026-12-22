/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp;

import android.os.Handler;
import android.os.Looper;

import androidx.collection.LongSparseArray;

import org.telegram.mcp.core.ChatInfo;
import org.telegram.mcp.core.ContentSanitizer;
import org.telegram.mcp.core.DraftInfo;
import org.telegram.mcp.core.McpBackend;
import org.telegram.mcp.core.McpToolException;
import org.telegram.mcp.core.MessageInfo;
import org.telegram.mcp.core.RateLimiter;
import org.telegram.mcp.core.SendOutcome;
import org.telegram.mcp.core.UnreadChat;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Bridges MCP tools to Telegram's own controllers. Reads only exposed, non-secret, non-service chats. */
public final class TelegramMcpBackend implements McpBackend {
    private static final long SERVICE_CHAT_ID = 777000L;
    private static final int SEARCH_SCAN_LIMIT = 2000;
    private final McpRuntime runtime;
    private final int account;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final RateLimiter sendLimiter = new RateLimiter();

    public TelegramMcpBackend(McpRuntime runtime, int account) {
        this.runtime = runtime;
        this.account = account;
    }

    private static final class DialogInfo {
        long id;
        String type;
        String title;
        String username;
        int unreadCount;
        int unreadMentions;
        int lastDate;
    }

    private void ensureAccount() throws McpToolException {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || UserConfig.getInstance(account).getClientUserId() == 0) {
            throw new McpToolException("No logged-in Telegram account is available.");
        }
    }

    private static boolean isHardBlocked(long chatId) {
        return chatId == 0 || chatId == SERVICE_CHAT_ID
                || DialogObject.isEncryptedDialog(chatId)
                || DialogObject.isFolderDialogId(chatId);
    }

    private DialogInfo requireExposed(long chatId) throws McpToolException {
        ensureAccount();
        if (isHardBlocked(chatId) || !runtime.getExposedChats().isExposed(account, chatId)) {
            throw new McpToolException("Chat is not exposed to MCP. The phone owner must enable it in MCP settings.");
        }
        DialogInfo info = callOnUi(() -> buildDialogInfo(chatId));
        if (info == null) {
            throw new McpToolException("Chat is not available on this account.");
        }
        return info;
    }

    private DialogInfo buildDialogInfo(long chatId) {
        if (isHardBlocked(chatId)) {
            return null;
        }
        MessagesController controller = MessagesController.getInstance(account);
        TLRPC.Dialog dialog = controller.dialogs_dict.get(chatId);
        if (dialog == null) {
            return null;
        }
        DialogInfo info = new DialogInfo();
        info.id = chatId;
        info.lastDate = dialog.last_message_date;
        info.unreadCount = Math.max(0, dialog.unread_count);
        info.unreadMentions = Math.max(0, dialog.unread_mentions_count);
        long selfId = UserConfig.getInstance(account).getClientUserId();
        if (chatId == selfId) {
            info.type = "saved";
            info.title = "Saved Messages";
        } else if (DialogObject.isUserDialog(chatId)) {
            TLRPC.User user = controller.getUser(chatId);
            info.type = "private";
            info.title = displayName(user);
            info.username = user == null || user.username == null || user.username.isEmpty() ? null : user.username;
        } else {
            TLRPC.Chat chat = controller.getChat(-chatId);
            if (chat == null) {
                return null;
            }
            info.type = ChatObject.isChannel(chat) && !chat.megagroup ? "channel" : "group";
            info.title = chat.title == null || chat.title.isEmpty() ? "Unnamed chat" : chat.title;
            info.username = ChatObject.getPublicUsername(chat);
        }
        return info;
    }

    private static String displayName(TLRPC.User user) {
        if (user == null) {
            return "Unknown";
        }
        String first = user.first_name == null ? "" : user.first_name.trim();
        String last = user.last_name == null ? "" : user.last_name.trim();
        String name = (first + " " + last).trim();
        if (!name.isEmpty()) {
            return name;
        }
        if (user.username != null && !user.username.isEmpty()) {
            return "@" + user.username;
        }
        return "Unknown";
    }

    private String displayNameForPeer(long peerId) {
        if (peerId == 0) {
            return "Unknown";
        }
        MessagesController controller = MessagesController.getInstance(account);
        if (peerId == UserConfig.getInstance(account).getClientUserId()) {
            return "You";
        }
        if (peerId > 0) {
            return displayName(controller.getUser(peerId));
        }
        TLRPC.Chat chat = controller.getChat(-peerId);
        return chat == null || chat.title == null || chat.title.isEmpty() ? "Unknown" : chat.title;
    }

    private List<DialogInfo> eligibleDialogsOnUi() {
        ensureAccountUnchecked();
        MessagesController controller = MessagesController.getInstance(account);
        LongSparseArray<TLRPC.Dialog> dict = controller.dialogs_dict;
        ArrayList<DialogInfo> result = new ArrayList<>();
        for (int i = 0; i < dict.size(); i++) {
            TLRPC.Dialog dialog = dict.valueAt(i);
            if (dialog == null || dialog.isFolder || isHardBlocked(dialog.id)) {
                continue;
            }
            DialogInfo info = buildDialogInfo(dialog.id);
            if (info != null) {
                result.add(info);
            }
        }
        Collections.sort(result, (a, b) -> Integer.compare(b.lastDate, a.lastDate));
        return result;
    }

    private void ensureAccountUnchecked() {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || UserConfig.getInstance(account).getClientUserId() == 0) {
            throw new IllegalStateException("No logged-in Telegram account");
        }
    }

    /** Used only by the on-device settings UI to show selectable, non-secret dialogs. */
    public List<ChatInfo> listSelectableChats() throws McpToolException {
        ensureAccount();
        List<DialogInfo> dialogs = callOnUi(this::eligibleDialogsOnUi);
        ArrayList<ChatInfo> result = new ArrayList<>();
        for (DialogInfo d : dialogs) {
            result.add(new ChatInfo(d.id, d.type, d.title, d.username, d.unreadCount, d.unreadMentions, d.lastDate));
        }
        return result;
    }

    @Override
    public List<ChatInfo> listChats(int limit) throws McpToolException {
        ensureAccount();
        Set<Long> exposed = runtime.getExposedChats().getExposed(account);
        if (exposed.isEmpty()) {
            return new ArrayList<>();
        }
        List<DialogInfo> dialogs = callOnUi(this::eligibleDialogsOnUi);
        ArrayList<ChatInfo> result = new ArrayList<>();
        for (DialogInfo d : dialogs) {
            if (exposed.contains(d.id)) {
                result.add(new ChatInfo(d.id, d.type, d.title, d.username, d.unreadCount, d.unreadMentions, d.lastDate));
                if (result.size() >= limit) {
                    break;
                }
            }
        }
        return result;
    }

    @Override
    public List<MessageInfo> getMessages(long chatId, int limit, Long beforeId) throws McpToolException {
        requireExposed(chatId);
        int maxId = beforeId == null ? 0 : (int) Math.min(Integer.MAX_VALUE, Math.max(0, beforeId));
        ArrayList<MessagesStorage.McpStoredMessage> stored = MessagesStorage.getInstance(account)
                .getMcpMessages(chatId, limit, maxId, MessagesStorage.MCP_MODE_LATEST);
        return toMessageInfos(stored);
    }

    @Override
    public List<MessageInfo> searchMessages(long chatId, String query, int limit, Long beforeId) throws McpToolException {
        requireExposed(chatId);
        int maxId = beforeId == null ? 0 : (int) Math.min(Integer.MAX_VALUE, Math.max(0, beforeId));
        ArrayList<MessagesStorage.McpStoredMessage> stored = MessagesStorage.getInstance(account)
                .getMcpMessages(chatId, SEARCH_SCAN_LIMIT, maxId, MessagesStorage.MCP_MODE_SCAN);
        String needle = query.toLowerCase(Locale.ROOT);
        ArrayList<MessagesStorage.McpStoredMessage> matched = new ArrayList<>();
        if (stored != null) {
            for (MessagesStorage.McpStoredMessage message : stored) {
                if (message.text != null && message.text.toLowerCase(Locale.ROOT).contains(needle)) {
                    matched.add(message);
                    if (matched.size() >= limit) {
                        break;
                    }
                }
            }
        }
        return toMessageInfos(matched);
    }

    @Override
    public List<UnreadChat> getUnread(Long chatId, int limit) throws McpToolException {
        ensureAccount();
        List<DialogInfo> dialogs = callOnUi(this::eligibleDialogsOnUi);
        Set<Long> exposed = runtime.getExposedChats().getExposed(account);
        ArrayList<UnreadChat> result = new ArrayList<>();
        int remaining = limit;
        for (DialogInfo d : dialogs) {
            if (remaining <= 0) {
                break;
            }
            if (!exposed.contains(d.id)) {
                continue;
            }
            if (chatId != null && d.id != chatId) {
                continue;
            }
            if (chatId == null && d.unreadCount <= 0) {
                continue;
            }
            int wanted = Math.min(Math.max(1, d.unreadCount), remaining);
            ArrayList<MessagesStorage.McpStoredMessage> stored = MessagesStorage.getInstance(account)
                    .getMcpMessages(d.id, wanted, 0, MessagesStorage.MCP_MODE_UNREAD);
            if ((stored == null || stored.isEmpty()) && chatId == null) {
                continue;
            }
            UnreadChat item = new UnreadChat();
            item.chat_id = d.id;
            item.title = d.title;
            item.type = d.type;
            item.unread_count = d.unreadCount;
            item.unread_mentions = d.unreadMentions;
            item.messages = toMessageInfos(stored);
            result.add(item);
            remaining -= item.messages.size();
        }
        return result;
    }

    @Override
    public DraftInfo createDraft(long chatId, String text) throws McpToolException {
        requireExposed(chatId);
        int length = text.codePointCount(0, text.length());
        try {
            callOnUi(() -> {
                MediaDataController.getInstance(account).saveDraft(chatId, 0, text, null, null, false, 0);
                return null;
            });
        } catch (McpToolException e) {
            throw e;
        }
        return new DraftInfo(chatId, true, length);
    }

    @Override
    public SendOutcome sendMessage(long chatId, String text) throws McpToolException {
        DialogInfo info = requireExposed(chatId);
        long now = System.currentTimeMillis();
        if (!sendLimiter.allow("send", 5, 60_000L, now)) {
            throw new McpToolException("Send rate limit exceeded (maximum 5 per minute). Wait before trying again.");
        }
        String approval = runtime.getApprovals().request(chatId, info.title, text);
        String hashPrefix = ContentSanitizer.sha256Prefix(text, 12);
        if ("approved".equals(approval)) {
            try {
                callOnUi(() -> {
                    SendMessagesHelper.getInstance(account).sendMessage(SendMessagesHelper.SendMessageParams.of(text, chatId));
                    return null;
                });
            } catch (McpToolException e) {
                return new SendOutcome(chatId, false, "unavailable", "Approved on phone, but Telegram could not queue the message.", hashPrefix, System.currentTimeMillis());
            }
            return new SendOutcome(chatId, true, "queued", "Approved on phone and queued for sending.", hashPrefix, System.currentTimeMillis());
        }
        String status = "denied".equals(approval) ? "denied" : ("timed_out".equals(approval) ? "timed_out" : "unavailable");
        String detail = "denied".equals(status) ? "Denied on the phone; nothing was sent."
                : ("timed_out".equals(status) ? "Approval timed out on the phone; nothing was sent."
                : "Approval was cancelled; nothing was sent.");
        return new SendOutcome(chatId, false, status, detail, hashPrefix, System.currentTimeMillis());
    }

    private ArrayList<MessageInfo> toMessageInfos(ArrayList<MessagesStorage.McpStoredMessage> stored) throws McpToolException {
        ArrayList<MessageInfo> result = new ArrayList<>();
        if (stored == null || stored.isEmpty()) {
            return result;
        }
        List<String> names = callOnUi(() -> {
            ArrayList<String> resolved = new ArrayList<>();
            for (MessagesStorage.McpStoredMessage message : stored) {
                resolved.add(displayNameForPeer(message.fromId));
            }
            return resolved;
        });
        for (int i = 0; i < stored.size(); i++) {
            MessagesStorage.McpStoredMessage message = stored.get(i);
            String text = ContentSanitizer.redactLoginCodes(message.text);
            if (text == null) {
                text = "";
            }
            if (text.isEmpty() && message.mediaType != null) {
                text = "[" + message.mediaType + "]";
            }
            result.add(new MessageInfo(message.id, message.date, message.fromId, names.get(i), message.outgoing, text, message.mediaType));
        }
        return result;
    }

    private <T> T callOnUi(Callable<T> callable) throws McpToolException {
        try {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                return callable.call();
            }
            FutureTask<T> task = new FutureTask<>(callable);
            mainHandler.post(task);
            return task.get(12, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            throw new McpToolException("Telegram is busy; try again.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new McpToolException("Request cancelled.");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof McpToolException) {
                throw (McpToolException) cause;
            }
            throw new McpToolException("Telegram is not ready; try again.");
        } catch (McpToolException e) {
            throw e;
        } catch (Exception e) {
            throw new McpToolException("Telegram is not ready; try again.");
        }
    }
}
