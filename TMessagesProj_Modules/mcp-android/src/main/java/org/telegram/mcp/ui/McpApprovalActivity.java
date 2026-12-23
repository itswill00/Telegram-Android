/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp.ui;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.telegram.mcp.ApprovalManager;
import org.telegram.mcp.McpConstants;
import org.telegram.mcp.McpRuntime;
import org.telegram.ui.ActionBar.AlertDialog;

/** One-time send approval using Telegram's native dialog. */
public final class McpApprovalActivity extends Activity {
    public static final String EXTRA_REQUEST_ID = "request_id";
    private ApprovalManager.PendingApproval approval;
    private AlertDialog dialog;
    private boolean resolved;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        overridePendingTransition(0, 0);
        McpRuntime runtime = McpRuntime.get(this);
        String id = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_REQUEST_ID);
        approval = runtime.getApprovals().getPending(id);
        if (approval == null) {
            Toast.makeText(this, "This approval request has expired.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        String message = "MCGram MCP wants to send this message.\n\nChat: " + approval.chatTitle + "  (ID " + approval.chatId + ")\n\n"
                + approval.text
                + "\n\nNothing is sent unless you tap Approve & send. This request expires after 2 minutes and is valid once.";
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("MCGram: approve send?");
        builder.setMessage(message);
        builder.setNegativeButton("Deny", (d, which) -> resolve(false));
        builder.setPositiveButton("Approve & send", (d, which) -> resolve(true));
        builder.setOnCancelListener(d -> resolve(false));
        dialog = builder.create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
        handler.postDelayed(() -> {
            if (!resolved) {
                resolved = true;
                if (dialog != null && dialog.isShowing()) {
                    dialog.dismiss();
                }
                Toast.makeText(this, "Approval request expired; nothing was sent.", Toast.LENGTH_LONG).show();
                finish();
            }
        }, McpConstants.APPROVAL_TIMEOUT_MS + 400L);
    }

    private void resolve(boolean approved) {
        if (resolved || approval == null) {
            return;
        }
        resolved = true;
        handler.removeCallbacksAndMessages(null);
        boolean accepted = McpRuntime.get(this).getApprovals().resolve(approval.id, approved);
        Toast.makeText(this, accepted ? (approved ? "Approved" : "Denied") : "This approval request already expired; nothing was sent.", Toast.LENGTH_SHORT).show();
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }
        finish();
        overridePendingTransition(0, 0);
    }

    @Override
    public void onBackPressed() {
        resolve(false);
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(0, 0);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (!resolved && approval != null && isFinishing()) {
            resolved = true;
            McpRuntime.get(this).getApprovals().resolve(approval.id, false);
        }
        super.onDestroy();
    }
}
