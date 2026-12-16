package com.mehtank.androminion.util;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.util.LruCache;

import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.Cards;

/**
 * Finds the images that were bundled with the app, see cardImages.dir in app/build.gradle.
 */
public class CardImages {
    /** The images of split piles are smaller than this, and too blurry for a tile */
    private static final int MIN_ART_SIZE = 150;

    private static Set<String> names;
    /** Safe name of a card -> name of its image, or null if it has none */
    private static final Map<String, String> found = new HashMap<String, String>();

    private static final LruCache<String, Bitmap> images = new LruCache<String, Bitmap>(
            (int) Math.min(48 << 20, Runtime.getRuntime().maxMemory() / 8)) {
        @Override
        protected int sizeOf(String name, Bitmap image) {
            return image.getByteCount();
        }
    };

    /** The part of a card image that shows the picture, without the frame, the name and the rules */
    public static class Art {
        public final Bitmap image;
        public final Rect part;

        private Art(Bitmap image) {
            this.image = image;
            int w = image.getWidth();
            int h = image.getHeight();
            // Cards that lie sideways have their cost and their type in the upper corners, so only take the middle
            this.part = w < h ? new Rect(w * 8 / 100, h * 12 / 100, w * 92 / 100, h * 51 / 100)
                    : new Rect(w * 27 / 100, h * 12 / 100, w * 73 / 100, h * 69 / 100);
        }
    }

    /** @return false if this version of the app was built without images */
    public static boolean isAvailable(Context context) {
        return !getNames(context).isEmpty();
    }

    private static synchronized Set<String> getNames(Context context) {
        if (names == null) {
            try {
                names = new HashSet<String>(Arrays.asList(context.getAssets().list("cards")));
            } catch (IOException e) {
                names = new HashSet<String>();
            }
        }
        return names;
    }

    /** @return the name of the bundled image, or null if there is none */
    public static String find(Context context, MyCard card) {
        return find(context, card.originalSafeName);
    }

    private static synchronized String find(Context context, String safeName) {
        if (!found.containsKey(safeName))
            found.put(safeName, search(context, safeName));
        return found.get(safeName);
    }

    private static String search(Context context, String safeName) {
        Set<String> names = getNames(context);
        String name = safeName.toLowerCase(Locale.US).replace(" ", "") + ".jpg";
        if (names.contains(name))
            return name;

        // Some piles are named differently inside the game, e.g. "VirtualKnight" for Knights
        int id = context.getResources().getIdentifier(safeName + "_name", "string", context.getPackageName());
        if (names.isEmpty() || id == 0)
            return null;
        Configuration english = new Configuration(context.getResources().getConfiguration());
        english.setLocale(Locale.ENGLISH);
        name = context.createConfigurationContext(english).getString(id).toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "") + ".jpg";
        return names.contains(name) ? name : null;
    }

    /** @return the image if it has been loaded before, otherwise null */
    public static Bitmap getLoaded(String name) {
        return images.get(name);
    }

    /** @param name see find() */
    public static Bitmap load(Context context, String name) {
        Bitmap image = images.get(name);
        if (image == null) {
            image = FileManager.getBundledCardImage(context, name);
            if (image != null)
                images.put(name, image);
        }
        return image;
    }

    /** @return the picture on the card, or null if there is none */
    public static Art getArt(Context context, MyCard card) {
        Bitmap image = getImage(context, card.originalSafeName);
        if (image != null && Math.min(image.getWidth(), image.getHeight()) < MIN_ART_SIZE) {
            Card first = getFirstOfPile(Cards.cardNameToCard.get(card.originalSafeName));
            image = first == null ? null : getImage(context, first.getSafeName());
        }
        return image == null ? null : new Art(image);
    }

    private static Bitmap getImage(Context context, String safeName) {
        String name = find(context, safeName);
        return name == null ? null : load(context, name);
    }

    /** @return the card that lies on top of a split pile when the game starts, which is the cheaper one */
    private static Card getFirstOfPile(Card pile) {
        Card first = null;
        for (Map.Entry<Card, Card> entry : Cards.variablePileCardToRandomizer.entrySet()) {
            if (entry.getValue().equals(pile) && (first == null || entry.getKey().getCost(null) < first.getCost(null)))
                first = entry.getKey();
        }
        return first;
    }
}
