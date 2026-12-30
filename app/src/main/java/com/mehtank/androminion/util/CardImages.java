package com.mehtank.androminion.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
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

import com.mehtank.androminion.R;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.Cards;

/**
 * Finds the images that were bundled with the app, see cardImages.dir in app/build.gradle.
 */
public class CardImages {
    /** The images of split piles are smaller than this, and too blurry for a tile. For pictures 200 pixels wide. */
    private static final int MIN_ART_SIZE = 150;
    /** The width of the pictures compared to the 200 pixels of the originals, see getScale() */
    private static float scale = 0;

    private static Set<String> names;
    /** Safe name of a card -> name of its image, or null if it has none */
    private static final Map<String, String> found = new HashMap<String, String>();

    /** The kinds of pictures, see findSource(): the old ones that were made larger by AI are UPSCALED */
    public enum Kind { NEW, OLD, UPSCALED }

    /** Name of an image without its ending -> where it is from, see findSource() */
    private static Map<String, String[]> sources;

    private static final LruCache<String, Bitmap> images = new LruCache<String, Bitmap>(
            (int) Math.min(48 << 20, Runtime.getRuntime().maxMemory() / 8)) {
        @Override
        protected int sizeOf(String name, Bitmap image) {
            return image.getByteCount();
        }
    };

    /**
     * The basic cards have a big coin or a number with a shield in their picture. The tiles show a part of the
     * picture without it: left, top, right and bottom in percent of the image. The tiles show what the card is
     * worth with their own symbols instead.
     */
    private static final Map<String, int[]> PARTS_WITHOUT_NUMBERS = new HashMap<String, int[]>();
    static {
        addPart(Cards.copper, 8, 43, 91, 84); // the coins below the big coin
        addPart(Cards.silver, 8, 43, 91, 84);
        addPart(Cards.gold, 8, 43, 91, 84);
        addPart(Cards.platinum, 8, 43, 91, 84);
        addPart(Cards.potion, 7, 30, 92, 84); // no number, but the bottle is in the lower half
        addPart(Cards.curse, 7, 16, 93, 57); // the crow above the "-1"
        addPart(Cards.estate, 7, 40, 93, 86); // the house below the number
        addPart(Cards.duchy, 7, 40, 93, 67); // the castle
        addPart(Cards.province, 7, 40, 93, 86); // the flag and the ruins
        addPart(Cards.colony, 7, 40, 93, 66); // the city
    }

    private static void addPart(Card card, int left, int top, int right, int bottom) {
        PARTS_WITHOUT_NUMBERS.put(card.getSafeName(), new int[] { left, top, right, bottom });
    }

    /** The part of a card image that shows the picture, without the frame, the name and the rules */
    public static class Art {
        public final Bitmap image;
        public final Rect part;

        /** @param percent see PARTS_WITHOUT_NUMBERS, or null for the usual part of the card */
        private Art(Bitmap image, int[] percent) {
            this.image = image;
            int w = image.getWidth();
            int h = image.getHeight();
            if (percent != null)
                this.part = new Rect(w * percent[0] / 100, h * percent[1] / 100, w * percent[2] / 100, h * percent[3] / 100);
            // Cards that lie sideways have their cost and their type in the upper corners, so only take the middle
            else if (w < h)
                this.part = new Rect(w * 8 / 100, h * 12 / 100, w * 92 / 100, h * 51 / 100);
            else
                this.part = new Rect(w * 27 / 100, h * 12 / 100, w * 73 / 100, h * 69 / 100);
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

    /** @return whether the app has an image of this card */
    public static boolean has(Context context, Card card) {
        return find(context, card.getSafeName()) != null;
    }

    private static synchronized String find(Context context, String safeName) {
        if (!found.containsKey(safeName))
            found.put(safeName, search(context, safeName));
        return found.get(safeName);
    }

    /** The pictures can be WebP, e.g. made sharper with tools/upscale_card_images.py, or JPEG */
    private static String withType(Set<String> names, String name) {
        if (names.contains(name + ".webp"))
            return name + ".webp";
        return names.contains(name + ".jpg") ? name + ".jpg" : null;
    }

    private static String search(Context context, String safeName) {
        Set<String> names = getNames(context);
        String name = withType(names, safeName.toLowerCase(Locale.US).replace(" ", ""));
        if (name != null)
            return name;

        // Some piles are named differently inside the game, e.g. "VirtualKnight" for Knights
        int id = context.getResources().getIdentifier(safeName + "_name", "string", context.getPackageName());
        if (names.isEmpty() || id == 0)
            return null;
        Configuration english = new Configuration(context.getResources().getConfiguration());
        english.setLocale(Locale.ENGLISH);
        return withType(names, context.createConfigurationContext(english).getString(id).toLowerCase(Locale.US).replaceAll("[^a-z0-9]", ""));
    }

    /**
     * Each line of the list has the name of an image, its kind (new, old or upscaled) and for new ones the sheet that
     * it was cut from, with tabs between them.
     *
     * @param name see find()
     * @return the parts of the line, or null if the app was built without a list of that
     */
    private static synchronized String[] findSource(Context context, String name) {
        if (sources == null) {
            sources = new HashMap<String, String[]>();
            try (BufferedReader in = new BufferedReader(new InputStreamReader(
                    context.getAssets().open("cardinfo/picture-sources.txt"), StandardCharsets.UTF_8))) {
                for (String line = in.readLine(); line != null; line = in.readLine()) {
                    String[] parts = line.split("\t");
                    if (parts.length > 1)
                        sources.put(parts[0], parts);
                }
            } catch (IOException e) {
                // built without the list
            }
        }
        return sources.get(name.substring(0, name.lastIndexOf('.')));
    }

    /**
     * @param name see find()
     * @return what kind of picture it is, or null if the app was built without a list of that
     */
    public static Kind getKind(Context context, String name) {
        String[] source = findSource(context, name);
        for (Kind kind : Kind.values()) {
            if (source != null && source[1].equals(kind.name().toLowerCase(Locale.US)))
                return kind;
        }
        return null;
    }

    /**
     * @param name see find()
     * @return a line of text saying where the image is from, or null if the app was built without a list of that
     */
    public static String getSource(Context context, String name) {
        Kind kind = getKind(context, name);
        if (kind == null)
            return null;
        switch (kind) {
            case NEW:
                String[] source = findSource(context, name);
                return context.getString(R.string.picture_new, source.length > 2 ? source[2] : "?");
            case OLD:
                return context.getString(R.string.picture_old);
            default:
                return context.getString(R.string.picture_upscaled);
        }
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
        if (image != null && Math.min(image.getWidth(), image.getHeight()) < MIN_ART_SIZE * getScale(context)) {
            Card first = getFirstOfPile(Cards.cardNameToCard.get(card.originalSafeName));
            image = first == null ? null : getImage(context, first.getSafeName());
        }
        return image == null ? null : new Art(image, PARTS_WITHOUT_NUMBERS.get(card.originalSafeName));
    }

    /** @return the picture on a card that isn't one of the basic cards, or null if there is none */
    public static Art getArt(Context context, Card card) {
        Bitmap image = getImage(context, card.getSafeName());
        return image == null ? null : new Art(image, null);
    }

    /** @return 2 if the pictures were made twice the size of the originals, from the width of the picture of Copper */
    private static synchronized float getScale(Context context) {
        if (scale == 0) {
            scale = 1;
            Bitmap copper = getImage(context, Cards.copper.getSafeName());
            if (copper != null)
                scale = Math.max(1, Math.min(copper.getWidth(), copper.getHeight()) / 200f);
        }
        return scale;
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
