/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai;

import android.graphics.Typeface;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;

import org.telegram.ui.ActionBar.Theme;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Small safe Markdown renderer for assistant replies: fenced code, inline code, bold. */
public final class AiMarkdown {
    private static final Pattern INLINE_CODE = Pattern.compile("`([^`\\n]+)`");
    private static final Pattern BOLD = Pattern.compile("\\*\\*([^*\\n]+)\\*\\*");

    private AiMarkdown() {
    }

    public static CharSequence render(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        SpannableStringBuilder out = new SpannableStringBuilder();
        boolean codeBlock = false;
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();
            if (trimmed.startsWith("```")) {
                codeBlock = !codeBlock;
                continue;
            }
            if (i > 0) {
                out.append('\n');
            }
            if (codeBlock) {
                int start = out.length();
                out.append(line);
                out.setSpan(new TypefaceSpan("monospace"), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new BackgroundColorSpan(Theme.getColor(Theme.key_windowBackgroundGray)), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else {
                appendInline(out, line);
            }
        }
        return out;
    }

    private static void appendInline(SpannableStringBuilder out, String line) {
        int start = out.length();
        out.append(line);
        int end = out.length();
        applyInlineCode(out, start, end);
        applyBold(out, start, end);
    }

    private static void applyInlineCode(SpannableStringBuilder out, int from, int to) {
        Matcher matcher = INLINE_CODE.matcher(out.subSequence(from, to));
        while (matcher.find()) {
            int s = from + matcher.start(1);
            int e = from + matcher.end(1);
            out.setSpan(new TypefaceSpan("monospace"), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            out.setSpan(new BackgroundColorSpan(Theme.getColor(Theme.key_windowBackgroundGray)), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private static void applyBold(SpannableStringBuilder out, int from, int to) {
        Matcher matcher = BOLD.matcher(out.subSequence(from, to));
        while (matcher.find()) {
            int s = from + matcher.start(1);
            int e = from + matcher.end(1);
            out.setSpan(new StyleSpan(Typeface.BOLD), s, e, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }
}
