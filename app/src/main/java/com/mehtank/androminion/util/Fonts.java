package com.mehtank.androminion.util;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.util.TypedValue;

import androidx.core.content.res.ResourcesCompat;

import com.mehtank.androminion.R;

/**
 * The font that is chosen in the settings, for texts that are made in code. The layouts use the same attributes, see
 * Font.Standard and Font.Dominion in styles.xml.
 */
public class Fonts {

    /** @return the font of card names and types */
    public static Typeface getTitle(Context context) {
        return get(context, R.attr.titleFont, Typeface.NORMAL);
    }

    /** @return the font of headings */
    public static Typeface getHeading(Context context, boolean bold) {
        return get(context, R.attr.headingFont, bold ? Typeface.BOLD : Typeface.NORMAL);
    }

    /** @return the font of the numbers on coins and other symbols */
    public static Typeface getNumber(Context context) {
        return get(context, R.attr.numberFont, Typeface.BOLD);
    }

    /** @return the font of all other texts */
    public static Typeface getText(Context context, boolean bold) {
        return get(context, android.R.attr.fontFamily, bold ? Typeface.BOLD : Typeface.NORMAL);
    }

    /** @return how much larger the numbers on symbols have to be in their font, because its digits are low */
    public static float getNumberScale(Context context) {
        TypedValue value = new TypedValue();
        return context.getTheme().resolveAttribute(R.attr.numberScale, value, true) && value.type == TypedValue.TYPE_FLOAT
                ? value.getFloat() : 1;
    }

    private static Typeface get(Context context, int attribute, int style) {
        TypedValue value = new TypedValue();
        if (!context.getTheme().resolveAttribute(attribute, value, true) || value.string == null)
            return Typeface.defaultFromStyle(style);
        if (value.resourceId == 0)
            return Typeface.create(value.string.toString(), style);
        try {
            return Typeface.create(ResourcesCompat.getFont(context, value.resourceId), style);
        } catch (Resources.NotFoundException e) {
            return Typeface.defaultFromStyle(style);
        }
    }
}
