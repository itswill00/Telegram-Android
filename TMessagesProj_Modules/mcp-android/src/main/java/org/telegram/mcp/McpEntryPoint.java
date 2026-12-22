/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.mcp;

import org.telegram.mcp.ui.McpSettingsFragment;
import org.telegram.ui.ActionBar.BaseFragment;

/** Reflection entry point used by the small upstream hooks in SettingsActivity and LaunchActivity. */
public final class McpEntryPoint {
    private McpEntryPoint() {
    }

    public static BaseFragment newSettingsFragment() {
        return new McpSettingsFragment();
    }
}
