package com.mehtank.androminion.util;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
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
 * Finds the images of the cards: those in the player's folder, see getFolder(), and those that were bundled with the
 * app, see cardImages.dir in app/build.gradle.
 */
public class CardImages {
    /** The pictures can be WebP, e.g. made sharper with tools/upscale_card_images.py, or JPEG. WebP is preferred. */
    static final String[] TYPES = { ".webp", ".jpg" };

    /** The images of split piles are smaller than this, and too blurry for a tile. For pictures 200 pixels wide. */
    private static final int MIN_ART_SIZE = 150;
    /** The width of the pictures compared to the 200 pixels of the originals, see getScale() */
    private static float scale = 0;

    /** The files in the player's folder, and those bundled with the app */
    private static Set<String> ownNames, bundledNames;
    /** When the player's folder had changed last when it was read, see refresh() */
    private static long folderChanged;
    /** Goes up whenever the pictures have changed, see getVersion() */
    private static int version = 0;
    private static Context english;
    /** Safe name of a card -> name of its image, or null if it has none */
    private static final Map<String, String> found = new HashMap<String, String>();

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
        addPart(Cards.copper, 7, 43, 93, 84); // the coins below the big coin
        addPart(Cards.silver, 7, 43, 93, 84);
        addPart(Cards.gold, 7, 43, 93, 84);
        addPart(Cards.platinum, 7, 42, 93, 84);
        addPart(Cards.potion, 7, 30, 93, 84); // no number, but the bottle is in the lower half
        addPart(Cards.curse, 7, 15, 93, 56); // the crow above the "-1"
        addPart(Cards.estate, 7, 36, 93, 84); // the house below the number
        addPart(Cards.duchy, 7, 36, 93, 64); // the castle
        addPart(Cards.province, 7, 38, 93, 86); // the flag and the ruins
        addPart(Cards.colony, 7, 38, 93, 64); // the city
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

    /** @return false if there are no images, neither in the player's folder nor in this version of the app */
    public static synchronized boolean isAvailable(Context context) {
        readNames(context);
        return !ownNames.isEmpty() || !bundledNames.isEmpty();
    }

    /**
     * The folder for the player's own pictures: Android/data/com.mehtank.androminion/files/cards. The settings import
     * them from a zip, and they can also be copied there from a PC. They need the names from getFileNames().
     * @return null if the storage isn't there at the moment
     */
    public static File getFolder(Context context) {
        File files = context.getExternalFilesDir(null);
        File folder = files == null ? null : new File(files, "cards");
        return folder != null && (folder.isDirectory() || folder.mkdirs()) ? folder : null;
    }

    /** @return whether there are pictures in the player's folder */
    public static synchronized boolean hasOwn(Context context) {
        readNames(context);
        return !ownNames.isEmpty();
    }

    /** Looks for the pictures again, after they have changed */
    public static synchronized void reload() {
        version++;
        ownNames = null;
        found.clear();
        images.evictAll();
        scale = 0;
    }

    /** @return another number than before if the pictures have changed since then */
    public static synchronized int getVersion() {
        return version;
    }

    /** Looks for the pictures again if files were added to the player's folder or removed from it, e.g. from a PC */
    public static synchronized void refresh(Context context) {
        File folder = getFolder(context);
        if (ownNames != null && folderChanged != (folder == null ? 0 : folder.lastModified()))
            reload();
    }

    private static void readNames(Context context) {
        if (bundledNames == null) {
            bundledNames = new HashSet<String>();
            try {
                bundledNames.addAll(Arrays.asList(context.getAssets().list("cards")));
            } catch (IOException e) {
                // then there are none
            }
        }
        if (ownNames == null) {
            ownNames = new HashSet<String>();
            File folder = getFolder(context);
            folderChanged = folder == null ? 0 : folder.lastModified();
            String[] files = folder == null ? null : folder.list();
            if (files != null) {
                for (String file : files) {
                    for (String type : TYPES) {
                        if (file.endsWith(type))
                            ownNames.add(file);
                    }
                }
            }
        }
    }

    /** @return the names of the pictures of all cards, without the type of the file, such as "abandonedmine" */
    public static Set<String> getFileNames(Context context) {
        Set<String> names = new HashSet<String>();
        for (Card card : getCards())
            names.add(getFileName(context, card.getSafeName()));
        return names;
    }

    /** @return how many cards have a picture, and how many there are */
    public static int[] count(Context context) {
        int count = 0;
        List<Card> cards = getCards();
        for (Card card : cards) {
            if (find(context, card.getSafeName()) != null)
                count++;
        }
        return new int[] { count, cards.size() };
    }

    /** @return the cards that can have a picture. The engine has two more that nobody can hold, see GlossaryList. */
    private static List<Card> getCards() {
        List<Card> cards = new ArrayList<Card>(Cards.cardNameToCard.values());
        cards.remove(Cards.virtualRuins);
        cards.remove(Cards.victoryTokens);
        return cards;
    }

    /** @return the name of the image, or null if there is none */
    public static String find(Context context, MyCard card) {
        return find(context, card.originalSafeName);
    }

    private static synchronized String find(Context context, String safeName) {
        if (!found.containsKey(safeName))
            found.put(safeName, search(context, safeName));
        return found.get(safeName);
    }

    /** The player's own pictures come before those bundled with the app */
    private static String withType(String name) {
        for (Set<String> names : Arrays.asList(ownNames, bundledNames)) {
            for (String type : TYPES) {
                if (names.contains(name + type))
                    return name + type;
            }
        }
        return null;
    }

    private static String search(Context context, String safeName) {
        if (!isAvailable(context))
            return null;
        String name = withType(safeName.toLowerCase(Locale.US).replace(" ", ""));
        return name != null ? name : withType(getFileName(context, safeName));
    }

    /**
     * @return the card's English name in small letters, without spaces and punctuation. Some piles are named
     * differently inside the game, e.g. "VirtualKnight" for Knights.
     */
    private static synchronized String getFileName(Context context, String safeName) {
        int id = context.getResources().getIdentifier(safeName + "_name", "string", context.getPackageName());
        if (english == null) {
            Configuration configuration = new Configuration(context.getResources().getConfiguration());
            configuration.setLocale(Locale.ENGLISH);
            english = context.getApplicationContext().createConfigurationContext(configuration);
        }
        return (id == 0 ? safeName : english.getString(id)).toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "");
    }

    /** @return the image if it has been loaded before, otherwise null */
    public static Bitmap getLoaded(String name) {
        return images.get(name);
    }

    /** @param name see find() */
    public static Bitmap load(Context context, String name) {
        Bitmap image = images.get(name);
        if (image == null) {
            int before = getVersion();
            image = FileManager.getCardImage(context, name);
            synchronized (CardImages.class) {
                if (image != null && version == before) // otherwise it can be the old picture
                    images.put(name, image);
            }
        }
        return image;
    }

    /** @return the picture on the card, or null if there is none */
    public static Art getArt(Context context, MyCard card) {
        Bitmap image = getImage(context, card.originalSafeName);
        if (image != null && Math.min(image.getWidth(), image.getHeight()) < MIN_ART_SIZE * getScale(context)) {
            Card first = getFirstOfPile(Cards.cardNameToCard.get(card.originalSafeName));
            if (first != null) // a player's own picture of a single card can be small, too, but it is all there is
                image = getImage(context, first.getSafeName());
        }
        return image == null ? null : new Art(image, PARTS_WITHOUT_NUMBERS.get(card.originalSafeName));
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
