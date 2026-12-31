package com.mehtank.androminion.util;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import com.vdom.core.Expansion;

/**
 * The symbols of the expansions, bundled with the app like the card pictures, see cardImages.dir in app/build.gradle.
 * They are black shapes: whoever shows one tints it in the colour of the text next to it.
 */
public class ExpansionIcons {
    /** The pictures by file name, null for one that isn't bundled */
    private static final Map<String, Bitmap> loaded = new HashMap<String, Bitmap>();

    /** The widest symbol (Base) is this much wider than high. All of them get a box this wide, so that names line up. */
    private static final float BOX_RATIO = 1.4f;

    /**
     * @param heightDp how high the symbol is shown
     * @return the symbol of the expansion in the middle of a box of the same width for all, not tinted yet, or null if
     *         the app has none
     */
    public static Drawable get(Context context, Expansion expansion, float heightDp) {
        return get(context, expansion, heightDp, true);
    }

    /** @return the symbol without space beside it, for a place of its own, see get() */
    public static Drawable getNarrow(Context context, Expansion expansion, float heightDp) {
        return get(context, expansion, heightDp, false);
    }

    private static Drawable get(Context context, Expansion expansion, float heightDp, boolean inBox) {
        Bitmap bitmap = expansion == null ? null : load(context, getFileName(expansion));
        if (bitmap == null)
            return null;
        int height = Math.round(heightDp * context.getResources().getDisplayMetrics().density);
        int boxWidth = Math.round(height * BOX_RATIO);
        float scale = Math.min((float) height / bitmap.getHeight(), (float) boxWidth / bitmap.getWidth());
        int width = Math.max(1, Math.round(bitmap.getWidth() * scale)), shownHeight = Math.max(1, Math.round(bitmap.getHeight() * scale));
        if (!inBox)
            boxWidth = width;
        Bitmap box = Bitmap.createBitmap(boxWidth, height, Bitmap.Config.ARGB_8888);
        new Canvas(box).drawBitmap(Bitmap.createScaledBitmap(bitmap, width, shownHeight, true),
                (boxWidth - width) / 2f, (height - shownHeight) / 2f, new Paint(Paint.FILTER_BITMAP_FLAG));
        box.setDensity(Bitmap.DENSITY_NONE); // its size in pixels is its size on the screen
        BitmapDrawable drawable = new BitmapDrawable(context.getResources(), box);
        drawable.setBounds(0, 0, boxWidth, height);
        return drawable;
    }

    /** @return the symbol of the expansion's second edition if it has one, see get() */
    public static Drawable getNewest(Context context, Expansion expansion, float heightDp) {
        return get(context, expansion == Expansion.Base ? Expansion.Base2E : expansion == Expansion.Intrigue ? Expansion.Intrigue2E : expansion, heightDp);
    }

    /** Both editions together have the symbol of the second edition */
    private static String getFileName(Expansion expansion) {
        if (expansion == Expansion.BaseAll)
            expansion = Expansion.Base2E;
        else if (expansion == Expansion.IntrigueAll)
            expansion = Expansion.Intrigue2E;
        else if (expansion == Expansion.Seaside2E || expansion == Expansion.SeasideAll) // these have only one
            expansion = Expansion.Seaside;
        else if (expansion == Expansion.Prosperity2E || expansion == Expansion.ProsperityAll)
            expansion = Expansion.Prosperity;
        else if (expansion == Expansion.Hinterlands2E || expansion == Expansion.HinterlandsAll)
            expansion = Expansion.Hinterlands;
        return expansion.name().toLowerCase(Locale.US) + ".png";
    }

    private static synchronized Bitmap load(Context context, String name) {
        if (loaded.containsKey(name))
            return loaded.get(name);
        Bitmap bitmap = null;
        try (InputStream in = context.getAssets().open("expansions/" + name)) {
            bitmap = BitmapFactory.decodeStream(in);
        } catch (IOException e) {
            // not bundled with this build
        }
        loaded.put(name, bitmap);
        return bitmap;
    }
}
