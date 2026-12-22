/*
 * This file is part of Unofficial Telegram MCP, a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp;

import android.app.Activity;
import android.content.Intent;

import org.telegram.mcp.ui.McpSettingsActivity;

/** Reflection entry point used by the small settings hook in the upstream app. */
public final class McpEntryPoint {
    private McpEntryPoint() {
    }

    public static void openSettings(Activity activity) {
        if (activity == null) {
            return;
        }
        Intent intent = new Intent(activity, McpSettingsActivity.class);
        activity.startActivity(intent);
    }
}
