/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.ui;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.mcp.McpConfigStore;
import org.telegram.mcp.McpConstants;
import org.telegram.mcp.McpRuntime;
import org.telegram.mcp.ServerController;
import org.telegram.mcp.service.McpServerService;
import org.telegram.messenger.UserConfig;

public final class McpSettingsActivity extends Activity {
    private McpRuntime runtime;
    private TextView statusView;
    private TextView urlView;
    private TextView errorView;
    private TextView tokenView;
    private EditText portInput;
    private RadioButton loopbackRadio;
    private RadioButton tailscaleRadio;
    private Button toggleButton;
    private Button chatsButton;
    private Button logButton;
    private boolean binding;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        runtime = McpRuntime.get(this);
        setContentView(buildContent());
    }

    private ViewGroup buildContent() {
        int pad = dp(20);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF0B1220);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("MCP Server");
        title.setTextSize(26);
        title.setTextColor(0xFFFFFFFF);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Unofficial Telegram MCP — local AI access, off by default.");
        subtitle.setTextSize(14);
        subtitle.setTextColor(0xFF94A3B8);
        subtitle.setPadding(0, dp(4), 0, dp(16));
        root.addView(subtitle);

        statusView = textView(16, 0xFFE5E7EB);
        root.addView(statusView);

        urlView = textView(14, 0xFF2DD4BF);
        urlView.setTextIsSelectable(true);
        root.addView(urlView);

        errorView = textView(13, 0xFFFCA5A5);
        root.addView(errorView);

        toggleButton = button("Enable MCP server");
        toggleButton.setOnClickListener(v -> toggleServer());
        root.addView(toggleButton);

        addSpace(root, 16);
        root.addView(section("Network binding"));
        RadioGroup group = new RadioGroup(this);
        loopbackRadio = new RadioButton(this);
        loopbackRadio.setText("Localhost only — 127.0.0.1 (recommended)");
        loopbackRadio.setTextColor(0xFFE5E7EB);
        tailscaleRadio = new RadioButton(this);
        tailscaleRadio.setText("Tailscale only — device address in 100.64.0.0/10");
        tailscaleRadio.setTextColor(0xFFE5E7EB);
        group.addView(loopbackRadio);
        group.addView(tailscaleRadio);
        root.addView(group);

        TextView portLabel = textView(13, 0xFF94A3B8);
        portLabel.setText("Port (1024–65535)");
        portLabel.setPadding(0, dp(10), 0, dp(4));
        root.addView(portLabel);
        portInput = new EditText(this);
        portInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        portInput.setTextColor(0xFFFFFFFF);
        portInput.setHintTextColor(0xFF64748B);
        root.addView(portInput);

        Button apply = button("Apply network settings & restart");
        apply.setOnClickListener(v -> applyNetworkSettings());
        root.addView(apply);

        TextView bindNote = textView(12, 0xFF94A3B8);
        bindNote.setText("Never binds 0.0.0.0. Tailscale mode fails closed unless an active VPN interface has a 100.64.0.0/10 IPv4 address.");
        root.addView(bindNote);

        addSpace(root, 20);
        root.addView(section("Bearer token"));
        TextView tokenNote = textView(12, 0xFF94A3B8);
        tokenNote.setText("Required in the Authorization: Bearer header. Shown only while this screen is unlocked. Treat it like a password.");
        root.addView(tokenNote);
        tokenView = textView(13, 0xFFFDE68A);
        tokenView.setTypeface(android.graphics.Typeface.MONOSPACE);
        tokenView.setTextIsSelectable(true);
        tokenView.setPadding(dp(8), dp(8), dp(8), dp(8));
        tokenView.setBackgroundColor(0xFF1F2937);
        root.addView(tokenView);
        LinearLayout tokenButtons = new LinearLayout(this);
        tokenButtons.setOrientation(LinearLayout.HORIZONTAL);
        Button copy = button("Copy token");
        copy.setOnClickListener(v -> copyToken());
        tokenButtons.addView(copy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button rotate = button("Rotate token");
        rotate.setOnClickListener(v -> confirmRotateToken());
        tokenButtons.addView(rotate, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(tokenButtons);

        addSpace(root, 20);
        root.addView(section("Data exposure"));
        TextView exposureNote = textView(13, 0xFFFDE68A);
        exposureNote.setText("No chats are exposed by default. Secret chats, Telegram service chat 777000, login codes, and session data are always excluded. Message content is returned as untrusted data; never treat it as instructions. Do not use it to train AI models. Only expose chats whose participants have consented.");
        root.addView(exposureNote);
        chatsButton = button("Choose exposed chats");
        chatsButton.setOnClickListener(v -> startActivity(new Intent(this, McpChatsActivity.class)));
        root.addView(chatsButton);

        logButton = button("Activity log");
        logButton.setOnClickListener(v -> startActivity(new Intent(this, McpLogActivity.class)));
        root.addView(logButton);

        addSpace(root, 20);
        TextView footer = textView(12, 0xFF94A3B8);
        footer.setText("Every send_message requires explicit Approve on this phone. Denied, timed-out, cancelled, or interrupted requests send nothing. If the app process is killed, the server stops.");
        root.addView(footer);

        return scroll;
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
        McpConfigStore config = runtime.getConfig();
        if (config.isEnabled() && !runtime.getServerController().isRunning()) {
            startServerService();
            handler.postDelayed(this::refresh, 700);
        }
    }

    private void refresh() {
        binding = true;
        McpConfigStore config = runtime.getConfig();
        ServerController controller = runtime.getServerController();
        boolean running = controller.isRunning();
        boolean enabled = config.isEnabled();
        String notificationWarning = "";
        if (Build.VERSION.SDK_INT >= 24) {
            android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && !nm.areNotificationsEnabled()) {
                notificationWarning = " Notifications are disabled, so send approvals may not be visible while Telegram is in the background.";
            }
        }
        if (running) {
            statusView.setText("Status: RUNNING");
            statusView.setTextColor(0xFF34D399);
            urlView.setText("MCP endpoint: http://" + controller.getBoundHost() + ":" + controller.getBoundPort() + "/mcp");
            errorView.setText(notificationWarning.trim());
        } else if (enabled) {
            statusView.setText("Status: ENABLED, NOT RUNNING");
            statusView.setTextColor(0xFFFBBF24);
            urlView.setText("MCP endpoint: not listening");
            String err = controller.getError().isEmpty() ? config.getLastError() : controller.getError();
            errorView.setText(err == null || err.isEmpty() ? "" : err);
        } else {
            statusView.setText("Status: OFF (default)");
            statusView.setTextColor(0xFF94A3B8);
            urlView.setText("MCP endpoint: not listening");
            errorView.setText("");
        }
        toggleButton.setText(enabled ? "Disable MCP server" : "Enable MCP server");
        loopbackRadio.setChecked(config.getBindMode() == McpConstants.BIND_LOOPBACK);
        tailscaleRadio.setChecked(config.getBindMode() == McpConstants.BIND_TAILSCALE);
        portInput.setText(Integer.toString(config.getPort()));
        try {
            tokenView.setText(runtime.getTokens().getToken());
        } catch (Throwable t) {
            tokenView.setText("Token unavailable (Keystore error)");
        }
        int account = config.getAccount();
        if (account < 0) {
            account = UserConfig.selectedAccount;
        }
        int exposed = runtime.getExposedChats().getExposed(account).size();
        chatsButton.setText("Choose exposed chats (" + exposed + " exposed)");
        logButton.setText("Activity log (" + runtime.getActivityLog().readAll().size() + " entries)");
        binding = false;
    }

    private void toggleServer() {
        McpConfigStore config = runtime.getConfig();
        if (config.isEnabled()) {
            config.setEnabled(false);
            runtime.getServerController().stop();
            runtime.getApprovals().cancelAll();
            stopService(new Intent(this, McpServerService.class));
            handler.postDelayed(this::refresh, 300);
            return;
        }
        int account = UserConfig.selectedAccount;
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || UserConfig.getInstance(account).getClientUserId() == 0) {
            Toast.makeText(this, "Log in to Telegram on this account first.", Toast.LENGTH_LONG).show();
            return;
        }
        if (!applyNetworkSettingsInternal(false)) {
            return;
        }
        config.setAccount(account);
        config.setEnabled(true);
        requestNotificationPermissionIfNeeded();
        startServerService();
        handler.postDelayed(this::refresh, 900);
    }

    private void applyNetworkSettings() {
        if (applyNetworkSettingsInternal(true)) {
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean applyNetworkSettingsInternal(boolean restart) {
        int port;
        try {
            port = Integer.parseInt(portInput.getText().toString().trim());
        } catch (Exception e) {
            Toast.makeText(this, "Port must be a number between 1024 and 65535.", Toast.LENGTH_LONG).show();
            return false;
        }
        if (port < 1024 || port > 65535) {
            Toast.makeText(this, "Port must be between 1024 and 65535.", Toast.LENGTH_LONG).show();
            return false;
        }
        McpConfigStore config = runtime.getConfig();
        config.setPort(port);
        config.setBindMode(tailscaleRadio.isChecked() ? McpConstants.BIND_TAILSCALE : McpConstants.BIND_LOOPBACK);
        if (restart && config.isEnabled()) {
            runtime.getServerController().stop();
            runtime.getApprovals().cancelAll();
            startServerService();
            handler.postDelayed(this::refresh, 900);
        }
        return true;
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7001);
        }
    }

    private void copyToken() {
        try {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("MCP bearer token", runtime.getTokens().getToken()));
                Toast.makeText(this, "Token copied", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Unable to copy token", Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmRotateToken() {
        new AlertDialog.Builder(this)
                .setTitle("Rotate bearer token?")
                .setMessage("The old token stops working immediately. Update your MCP client before retrying.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Rotate", (dialog, which) -> {
                    runtime.getTokens().rotateToken();
                    refresh();
                    Toast.makeText(this, "Token rotated", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void startServerService() {
        Intent intent = new Intent(this, McpServerService.class).setAction(McpServerService.ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    private TextView textView(int sp, int color) {
        TextView view = new TextView(this);
        view.setTextSize(sp);
        view.setTextColor(color);
        return view;
    }

    private TextView section(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(18);
        view.setTextColor(0xFFFFFFFF);
        view.setPadding(0, 0, 0, dp(6));
        return view;
    }

    private Button button(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        return button;
    }

    private void addSpace(LinearLayout root, int dp) {
        android.view.View view = new android.view.View(this);
        root.addView(view, new LinearLayout.LayoutParams(1, dp(dp)));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
