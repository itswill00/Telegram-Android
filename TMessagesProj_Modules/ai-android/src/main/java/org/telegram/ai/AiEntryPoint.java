/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai;

import org.telegram.ai.ui.AiAssistantFragment;
import org.telegram.ai.ui.AiSettingsFragment;
import org.telegram.ui.ActionBar.BaseFragment;

/** Reflection entry point used by the small SettingsActivity hook. */
public final class AiEntryPoint {
    private AiEntryPoint() {
    }

    public static BaseFragment newAssistantFragment() {
        return new AiAssistantFragment();
    }

    public static BaseFragment newSettingsFragment() {
        return new AiSettingsFragment();
    }
}
