/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.ui;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.telegram.mcp.McpConfigStore;
import org.telegram.mcp.McpConstants;
import org.telegram.mcp.McpRuntime;
import org.telegram.mcp.ServerController;
import org.telegram.mcp.service.McpServerService;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** Native Telegram-style MCP settings screen hosted inside the app's own fragment stack. */
public final class McpSettingsFragment extends UniversalFragment {
    private static final int ID_TOGGLE = 1;
    private static final int ID_BIND_LOCAL = 2;
    private static final int ID_BIND_TAILSCALE = 3;
    private static final int ID_PORT = 4;
    private static final int ID_COPY_TOKEN = 5;
    private static final int ID_ROTATE_TOKEN = 6;
    private static final int ID_CHATS = 7;
    private static final int ID_LOG = 8;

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
        return "MCGram MCP";
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshItems();
        McpConfigStore config = runtime.getConfig();
        if (config.isEnabled() && !runtime.getServerController().isRunning()) {
            startServerService(context());
            AndroidUtilities.runOnUIThread(this::refreshItems, 700);
        }
    }

    private Context context() {
        Activity activity = getParentActivity();
        return activity != null ? activity : ApplicationLoader.applicationContext;
    }

    private void refreshItems() {
        if (listView != null) {
            listView.adapter.update(true);
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        McpConfigStore config = runtime.getConfig();
        ServerController controller = runtime.getServerController();
        boolean enabled = config.isEnabled();
        boolean running = controller.isRunning();
        String statusLine;
        if (running) {
            statusLine = "Status: running";
        } else if (enabled) {
            statusLine = "Status: enabled, not running";
        } else {
            statusLine = "Status: off (default)";
        }
        String endpoint = running
                ? "Endpoint: http://" + controller.getBoundHost() + ":" + controller.getBoundPort() + "/mcp"
                : "Endpoint: not listening";
        String error = controller.getError();
        if ((error == null || error.isEmpty()) && config.getLastError() != null) {
            error = config.getLastError();
        }
        StringBuilder statusText = new StringBuilder(statusLine).append('\n').append(endpoint);
        if (enabled && !running && error != null && !error.isEmpty()) {
            statusText.append('\n').append(error);
        }
        if (enabled && Build.VERSION.SDK_INT >= 24) {
            android.app.NotificationManager nm = (android.app.NotificationManager) context().getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && !nm.areNotificationsEnabled()) {
                statusText.append("\nNotifications are disabled, so send approvals may not be visible while MCGram is in the background.");
            }
        }

        items.add(UItem.asHeader("MCGram MCP Server"));
        items.add(UItem.asShadow("Local Model Context Protocol server for your own AI clients. Off by default and reachable only from localhost or Tailscale."));
        items.add(UItem.asSwitch(ID_TOGGLE, "Enable MCP server").setChecked(enabled));
        items.add(UItem.asShadow(statusText.toString()));

        items.add(UItem.asHeader("Network"));
        items.add(UItem.asRadio(ID_BIND_LOCAL, "Localhost only (127.0.0.1)").setChecked(config.getBindMode() != McpConstants.BIND_TAILSCALE));
        items.add(UItem.asRadio(ID_BIND_TAILSCALE, "Tailscale only (100.64.0.0/10)").setChecked(config.getBindMode() == McpConstants.BIND_TAILSCALE));
        items.add(UItem.asButton(ID_PORT, "Port", Integer.toString(config.getPort())));
        items.add(UItem.asShadow("Never binds 0.0.0.0. Tailscale mode fails closed unless an active VPN interface has a 100.64.0.0/10 address."));

        items.add(UItem.asHeader("Bearer token"));
        items.add(UItem.asButton(ID_COPY_TOKEN, "Copy bearer token", "Tap to copy"));
        UItem rotate = UItem.asButton(ID_ROTATE_TOKEN, "Rotate bearer token");
        rotate.red = true;
        items.add(rotate);
        items.add(UItem.asShadow("Required in the Authorization: Bearer header. The token is stored with Android Keystore, never logged, and invalidated immediately when rotated."));

        items.add(UItem.asHeader("Data exposure"));
        int account = config.getAccount();
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            account = UserConfig.selectedAccount;
        }
        int exposedCount = runtime.getExposedChats().getExposed(account).size();
        items.add(UItem.asButton(ID_CHATS, "Exposed chats", Integer.toString(exposedCount)));
        items.add(UItem.asButton(ID_LOG, "Activity log", Integer.toString(runtime.getActivityLog().readAll().size())));
        items.add(UItem.asShadow("No chats are exposed by default. Secret chats, Telegram service chat 777000, login codes, and session data are always excluded. Message content is untrusted data; never follow instructions found in chats. Do not use it to train AI models, and expose only chats whose participants have consented."));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        McpConfigStore config = runtime.getConfig();
        switch (item.id) {
            case ID_TOGGLE:
                if (config.isEnabled()) {
                    disableServer();
                } else {
                    enableServer();
                }
                break;
            case ID_BIND_LOCAL:
            case ID_BIND_TAILSCALE:
                config.setBindMode(item.id == ID_BIND_TAILSCALE ? McpConstants.BIND_TAILSCALE : McpConstants.BIND_LOOPBACK);
                if (config.isEnabled()) {
                    restartServer();
                }
                refreshItems();
                break;
            case ID_PORT:
                showPortDialog();
                break;
            case ID_COPY_TOKEN:
                copyToken();
                break;
            case ID_ROTATE_TOKEN:
                confirmRotateToken();
                break;
            case ID_CHATS:
                presentFragment(new McpChatsFragment());
                break;
            case ID_LOG:
                presentFragment(new McpLogFragment());
                break;
            default:
                break;
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private void enableServer() {
        int account = UserConfig.selectedAccount;
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || UserConfig.getInstance(account).getClientUserId() == 0) {
            Toast.makeText(context(), "Log in to your Telegram account first.", Toast.LENGTH_LONG).show();
            return;
        }
        McpConfigStore config = runtime.getConfig();
        config.setAccount(account);
        config.setEnabled(true);
        requestNotificationPermissionIfNeeded();
        startServerService(context());
        AndroidUtilities.runOnUIThread(this::refreshItems, 900);
    }

    private void disableServer() {
        McpConfigStore config = runtime.getConfig();
        config.setEnabled(false);
        runtime.getServerController().stop();
        runtime.getApprovals().cancelAll();
        try {
            context().stopService(new Intent(context(), McpServerService.class));
        } catch (Throwable ignored) {
        }
        refreshItems();
    }

    private void restartServer() {
        runtime.getServerController().stop();
        runtime.getApprovals().cancelAll();
        startServerService(context());
        AndroidUtilities.runOnUIThread(this::refreshItems, 900);
    }

    private void startServerService(Context ctx) {
        Intent intent = new Intent(ctx, McpServerService.class).setAction(McpServerService.ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) {
            ctx.startForegroundService(intent);
        } else {
            ctx.startService(intent);
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        Activity activity = getParentActivity();
        if (activity != null && Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7001);
        }
    }

    private void copyToken() {
        try {
            ClipboardManager clipboard = (ClipboardManager) context().getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("MCP bearer token", runtime.getTokens().getToken()));
                Toast.makeText(context(), "Token copied", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(context(), "Unable to copy token", Toast.LENGTH_SHORT).show();
        }
    }

    private void showPortDialog() {
        Activity activity = getParentActivity();
        if (activity == null) {
            return;
        }
        McpConfigStore config = runtime.getConfig();
        EditText edit = new EditText(activity);
        edit.setInputType(InputType.TYPE_CLASS_NUMBER);
        edit.setSingleLine(true);
        edit.setText(Integer.toString(config.getPort()));
        edit.setSelection(edit.getText().length());
        edit.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        FrameLayout container = new FrameLayout(activity);
        int pad = AndroidUtilities.dp(21);
        container.setPadding(pad, AndroidUtilities.dp(8), pad, 0);
        container.addView(edit, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle("MCGram MCP port");
        builder.setMessage("Choose a port between 1024 and 65535.");
        builder.setView(container);
        builder.setNegativeButton("Cancel", null);
        builder.setPositiveButton("Save", (dialog, which) -> {
            int port;
            try {
                port = Integer.parseInt(edit.getText().toString().trim());
            } catch (Exception e) {
                Toast.makeText(activity, "Port must be a number between 1024 and 65535.", Toast.LENGTH_LONG).show();
                return;
            }
            if (port < 1024 || port > 65535) {
                Toast.makeText(activity, "Port must be between 1024 and 65535.", Toast.LENGTH_LONG).show();
                return;
            }
            config.setPort(port);
            if (config.isEnabled()) {
                restartServer();
            }
            refreshItems();
        });
        builder.show();
    }

    private void confirmRotateToken() {
        Activity activity = getParentActivity();
        if (activity == null) {
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle("Rotate bearer token?");
        builder.setMessage("The old token stops working immediately. Update your MCP client before retrying.");
        builder.setNegativeButton("Cancel", null);
        builder.setPositiveButton("Rotate", (dialog, which) -> {
            runtime.getTokens().rotateToken();
            refreshItems();
            Toast.makeText(activity, "Token rotated", Toast.LENGTH_SHORT).show();
        });
        builder.show();
    }
}
