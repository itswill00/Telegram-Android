/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.ui;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.mcp.ApprovalManager;
import org.telegram.mcp.McpRuntime;

public final class McpApprovalActivity extends Activity {
    public static final String EXTRA_REQUEST_ID = "request_id";
    private ApprovalManager.PendingApproval approval;
    private boolean resolved;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setFinishOnTouchOutside(false);
        McpRuntime runtime = McpRuntime.get(this);
        String id = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_REQUEST_ID);
        approval = runtime.getApprovals().getPending(id);
        if (approval == null) {
            Toast.makeText(this, "This approval request has expired.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        int pad = dp(20);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(0xFF101828);

        TextView title = new TextView(this);
        title.setText("Approve MCP message?");
        title.setTextSize(22);
        title.setTextColor(0xFFFFFFFF);
        title.setGravity(Gravity.START);
        root.addView(title);

        TextView chat = new TextView(this);
        chat.setText("Chat: " + approval.chatTitle + "  (ID " + approval.chatId + ")");
        chat.setTextSize(15);
        chat.setTextColor(0xFF2DD4BF);
        chat.setPadding(0, dp(12), 0, dp(8));
        root.addView(chat);

        TextView warning = new TextView(this);
        warning.setText("Review the exact text below. Nothing is sent unless you tap Approve. This request expires after 2 minutes and is valid once.");
        warning.setTextSize(13);
        warning.setTextColor(0xFFFDE68A);
        root.addView(warning);

        TextView message = new TextView(this);
        message.setText(approval.text);
        message.setTextSize(16);
        message.setTextColor(0xFFE5E7EB);
        message.setTypeface(android.graphics.Typeface.MONOSPACE);
        message.setTextIsSelectable(true);
        message.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        message.setPadding(dp(12), dp(12), dp(12), dp(12));
        message.setBackgroundColor(0xFF1F2937);
        ScrollView messageScroll = new ScrollView(this);
        messageScroll.addView(message, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollParams.topMargin = dp(12);
        scrollParams.bottomMargin = dp(12);
        root.addView(messageScroll, scrollParams);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        Button deny = new Button(this);
        deny.setText("Deny");
        deny.setOnClickListener(v -> resolve(false));
        LinearLayout.LayoutParams left = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        left.rightMargin = dp(8);
        buttons.addView(deny, left);

        Button approve = new Button(this);
        approve.setText("Approve & send");
        approve.setOnClickListener(v -> resolve(true));
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        right.leftMargin = dp(8);
        buttons.addView(approve, right);
        root.addView(buttons);

        setContentView(root);
    }

    private void resolve(boolean approved) {
        if (resolved || approval == null) {
            return;
        }
        resolved = true;
        boolean accepted = McpRuntime.get(this).getApprovals().resolve(approval.id, approved);
        if (accepted) {
            Toast.makeText(this, approved ? "Approved" : "Denied", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "This approval request already expired; nothing was sent.", Toast.LENGTH_LONG).show();
        }
        finish();
    }

    @Override
    public void onBackPressed() {
        resolve(false);
    }

    @Override
    protected void onDestroy() {
        if (!resolved && approval != null && isFinishing()) {
            resolved = true;
            McpRuntime.get(this).getApprovals().resolve(approval.id, false);
        }
        super.onDestroy();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
