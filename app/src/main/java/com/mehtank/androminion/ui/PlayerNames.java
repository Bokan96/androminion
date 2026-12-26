package com.mehtank.androminion.ui;

import android.content.Context;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;

import androidx.core.graphics.ColorUtils;

import com.mehtank.androminion.R;

/**
 * Shows the names of players in questions, notices and the log in the colours of these players, the same as in their
 * rows.
 */
public class PlayerNames {
    public interface Source {
        /** @return the names of all players, in the order of their rows */
        String[] getNames();
    }

    /** The least contrast between a name and what is behind it, as for small text in the WCAG */
    private static final double MIN_CONTRAST = 4.5;
    private static final float STEP = 0.05f;

    private final Context context;
    private final Source source;

    public PlayerNames(Context context, Source source) {
        this.context = context;
        this.source = source;
    }

    /**
     * @param background the colour behind the text
     * @param card the name of a card in the text, or null. A player can have the same name.
     */
    public CharSequence color(CharSequence text, int background, String card) {
        if (text == null)
            return null;
        String s = text.toString();
        String[] names = source.getNames();
        SpannableString colored = new SpannableString(text);
        boolean[] done = new boolean[s.length()];
        if (card != null)
            mark(done, s.indexOf(card), card.length());

        // The longest name first: "Ana" isn't the player in "Ana Maria"
        boolean[] used = new boolean[names.length];
        for (int n = 0; n < names.length; n++) {
            int longest = -1;
            for (int i = 0; i < names.length; i++) {
                if (!used[i] && (longest < 0 || getLength(names[i]) > getLength(names[longest])))
                    longest = i;
            }
            used[longest] = true;
            String name = names[longest];
            if (getLength(name) == 0 || isShared(name, names))
                continue;
            int color = getReadable(GameTable.getPlayerColor(context.getResources(), longest), background);
            for (int at = s.indexOf(name); at >= 0; at = s.indexOf(name, at + name.length())) {
                int end = at + name.length();
                if (done[at] || done[end - 1] || !isWord(s, at, end))
                    continue;
                colored.setSpan(new ForegroundColorSpan(color), at, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                mark(done, at, name.length());
            }
        }
        return colored;
    }

    /** The text of a question or a notice, both of which are on a panel */
    public CharSequence colorOnPanel(CharSequence text) {
        return color(text, CardView.getThemeColor(context, R.attr.panelColor), null);
    }

    private static int getLength(String name) {
        return name == null ? 0 : name.length();
    }

    private static void mark(boolean[] done, int from, int length) {
        for (int i = from; from >= 0 && i < from + length; i++)
            done[i] = true;
    }

    /** @return whether several players have this name, so that no colour would be right */
    private static boolean isShared(String name, String[] names) {
        int count = 0;
        for (String other : names) {
            if (name.equals(other))
                count++;
        }
        return count > 1;
    }

    private static boolean isWord(String text, int from, int to) {
        return !(from > 0 && continuesWord(text.charAt(from - 1))) && !(to < text.length() && continuesWord(text.charAt(to)));
    }

    /** Chinese and Japanese have no spaces between words */
    private static boolean continuesWord(char c) {
        return Character.isLetterOrDigit(c) && c < 0x2E80;
    }

    /** @return the colour, as much lighter or darker as it takes to read it on the background */
    static int getReadable(int color, int background) {
        int towards = ColorUtils.calculateLuminance(background) < 0.2 ? 0xFFFFFFFF : 0xFF000000;
        int readable = color;
        for (float part = STEP; part < 1 && ColorUtils.calculateContrast(readable, background) < MIN_CONTRAST; part += STEP)
            readable = ColorUtils.blendARGB(color, towards, part);
        return readable;
    }
}
