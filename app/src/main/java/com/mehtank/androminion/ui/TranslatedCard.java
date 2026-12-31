package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.style.ReplacementSpan;
import android.text.style.StyleSpan;
import android.util.LruCache;

import androidx.annotation.NonNull;
import androidx.core.content.res.ResourcesCompat;

import com.mehtank.androminion.R;
import com.vdom.api.Card;
import com.vdom.core.Cards;
import com.vdom.core.Expansion;
import com.vdom.core.Type;

/**
 * A card image whose English texts are replaced by those of the app's language: its name, its rules and its types. The
 * frames of all cards have them at the same places, given here as parts of the image's width and height. Only the
 * letters are erased, so the paper behind them stays as it is. The numbers for the cost and the like stay, too.
 */
final class TranslatedCard {
    /** The shorter side of a card for the whole screen, so that its letters are sharp */
    private static final int LARGE = 832;
    /** What differs this much from the paper around it is a letter (0 to 255) */
    private static final int LETTER_CONTRAST = 24;
    /** The letters have a blurred edge this wide, for an image 416 pixels wide */
    private static final int LETTER_EDGE = 3;
    private static final int PAPER_RADIUS = 13;
    private static final int DARK_INK = 0xFF16110E, LIGHT_INK = 0xFFF6F1E6;

    /** The basic cards have a picture instead of rules */
    private static final List<Card> PICTURE_ONLY = Arrays.asList(Cards.copper, Cards.silver, Cards.gold, Cards.platinum,
            Cards.potion, Cards.curse, Cards.estate, Cards.duchy, Cards.province, Cards.colony);
    /** What the cards write in bold, wherever it is in the text: "+1 Card" and the like */
    private static final int[] BOLD = { R.string.card_card_single, R.string.card_cards_multiple, R.string.card_cards_many,
            R.string.card_action_single, R.string.card_actions_multiple, R.string.card_actions_many,
            R.string.card_buy_single, R.string.card_buys_multiple, R.string.card_buys_many,
            R.string.card_victory_token_single, R.string.card_victory_tokens_multiple, R.string.card_victory_tokens_many,
            R.string.card_coffers_single, R.string.card_coffers_multiple, R.string.card_coffers_many,
            R.string.card_villager_single, R.string.card_villagers_multiple, R.string.card_villagers_many };
    private static final Pattern COIN = Pattern.compile(Strings.COIN_SIGN);
    /** A coin stays on the same line as the signs around it */
    private static final Pattern COIN_WITH_SIGNS = Pattern.compile("([+\u2013-]?)(" + COIN.pattern() + ")([.,;:)]*)");
    /** A line that only separates two parts of the rules, or " - " between two sentences */
    private static final Pattern RULE = Pattern.compile("\\s*[-\u2013\u2014_]+\\s*"), INLINE_RULE = Pattern.compile("(?<=[.)]) [-\u2013\u2014] ");

    private static final LruCache<String, Bitmap> made = new LruCache<String, Bitmap>(3);
    private static final LruCache<String, Bitmap> madeSmall = new LruCache<String, Bitmap>(
            (int) Math.min(40 << 20, Runtime.getRuntime().maxMemory() / 8)) {
        @Override
        protected int sizeOf(String key, Bitmap card) {
            return card.getByteCount();
        }
    };

    /** What is written on a card. It has to be put together on the main thread, the card can be drawn on any. */
    static class Texts {
        private final Card card;
        private final String key, name, types, rules, heirloom;

        /** @param types the card's types as one line */
        Texts(Context context, Card card, String types) {
            this.card = card;
            this.types = types;
            key = getKey(context, card);
            name = Strings.getCardName(card);
            rules = Strings.getRules(card);
            Card heirloom = card.getHeirloom();
            this.heirloom = heirloom == null ? null : context.getString(R.string.type_heirloom) + ": " + Strings.getCardName(heirloom);
        }
    }

    private final Context context;
    private final Card card;
    private final Texts texts;
    /** The card with its English texts: as large as the result will be if that is smaller, and as it is in the app */
    private final Bitmap image, original;
    private final float width, height;
    private final Canvas canvas;
    private final Bitmap result;
    private final int step;
    private final Paint copy = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Typeface titleFont, textFont, boldFont;

    private static String getKey(Context context, Card card) {
        return context.getResources().getConfiguration().locale + card.getSafeName();
    }

    /** @param image the whole card */
    static Bitmap get(Context context, Texts texts, Bitmap image) {
        return get(made, texts.key, context, texts, image, 0, 0);
    }

    /** @return the card for a place of this size in the glossary's list. It can be made on any thread. */
    static Bitmap getSmall(Context context, Texts texts, Bitmap image, int width, int height) {
        return get(madeSmall, texts.key + width, context, texts, image, width, height);
    }

    /** @return the same if it has been made before, otherwise null */
    static Bitmap getMadeSmall(Context context, Card card, int width) {
        return madeSmall.get(getKey(context, card) + width);
    }

    private static Bitmap get(LruCache<String, Bitmap> made, String key, Context context, Texts texts, Bitmap image, int width, int height) {
        Bitmap translated = made.get(key);
        if (translated == null) {
            boolean small = width > 0;
            float scale = small ? Math.min((float) width / image.getWidth(), (float) height / image.getHeight())
                    : Math.max(1, (float) LARGE / Math.min(image.getWidth(), image.getHeight()));
            if (small) { // there is less to do on a small image
                Bitmap scaled = Bitmap.createScaledBitmap(image, Math.round(image.getWidth() * scale), Math.round(image.getHeight() * scale), true);
                translated = new TranslatedCard(context, texts, scaled, image, 1, 2).draw();
            } else {
                translated = new TranslatedCard(context, texts, image, image, scale, 1).draw();
            }
            made.put(key, translated);
        }
        return translated;
    }

    /**
     * @param scale how much larger than the image the result is
     * @param step see findPaper()
     */
    private TranslatedCard(Context context, Texts texts, Bitmap image, Bitmap original, float scale, int step) {
        this.context = context;
        this.texts = texts;
        this.card = texts.card;
        this.image = image;
        this.original = original;
        this.step = step;
        width = image.getWidth();
        height = image.getHeight();
        result = Bitmap.createBitmap(Math.round(width * scale), Math.round(height * scale), Bitmap.Config.ARGB_8888);
        canvas = new Canvas(result);
        canvas.scale(scale, scale);
        canvas.drawBitmap(image, 0, 0, copy);
        titleFont = ResourcesCompat.getFont(context, R.font.card_title);
        textFont = ResourcesCompat.getFont(context, R.font.card_text);
        boldFont = ResourcesCompat.getFont(context, R.font.card_text_bold);
    }

    private Bitmap draw() {
        String name = texts.name, types = texts.types;
        if (width > height) {
            float[] rows = findBanner(0.41f, 0.59f, 0, 0.16f, 0.035f, 0.09f);
            boolean found = rows != null && rows[1] - rows[0] > 0.05f && rows[1] - rows[0] < 0.085f;
            RectF banner = area(0.287f, found ? rows[0] : 0.028f, 0.713f, found ? rows[1] : 0.1f);
            drawLine(name, banner, 0.76f, erase(banner));

            // The expansion's symbol is at the right, above or below
            boolean symbolAbove = card.getExpansion() == Expansion.Menagerie || card.getExpansion() == Expansion.Allies;
            RectF box = area(0.045f, 0.722f, 0.95f, 0.957f);
            int ink = erase(box, symbolAbove ? area(0.92f, 0.7f, 1, 0.785f) : area(0.915f, 0.86f, 1, 1));
            drawRules(area(0.05f, 0.722f, 0.905f, 0.95f), ink, 0.05f, 0.022f);
            if (!symbolAbove)
                drawRibbon(types);
            return result;
        }

        boolean picture = PICTURE_ONLY.contains(card), treasure = card.is(Type.Treasure);
        RectF title = picture ? area(0.19f, 0.035f, 0.81f, 0.135f) : treasure ? area(0.17f, 0.028f, 0.832f, 0.103f) : area(0.052f, 0.028f, 0.948f, 0.103f);
        int titleInk = erase(title);
        drawLine(name, area(treasure ? 0.18f : 0.11f, title.top / height, treasure ? 0.82f : 0.89f, title.bottom / height), titleInk);

        // Some old cards have the types a bit lower. The cost is left of them, and it is wider with a potion or with debt.
        float[] rows = picture ? null : findBanner(0.4f, 0.65f, 0.82f, 1, 0.915f, 0.945f);
        boolean found = rows != null && rows[0] > 0.88f && rows[1] - rows[0] > 0.055f && rows[1] - rows[0] < 0.08f;
        float bannerTop = found ? rows[0] : 0.89f, bannerBottom = found ? rows[1] : 0.957f;
        boolean wideCost = card.costPotion() || card.getDebtCost(null) > 0 && card.getCost(null) > 0;
        RectF type = picture ? area(0.2f, 0.872f, 0.9f, 0.953f) : area(wideCost ? 0.29f : 0.178f, bannerTop + 0.003f, 0.935f, bannerBottom);
        int typeInk = erase(type, area(0.896f, 0.86f, 1, 1)); // the expansion's symbol
        type.left += width * 0.012f;
        type.right = width * 0.875f;
        drawLine(types, type, typeInk);

        if (!picture) {
            float bottom = bannerTop + 0.001f;
            if (texts.heirloom != null) { // it has its own strip below the rules
                RectF strip = area(0.08f, 0.846f, 0.92f, 0.887f);
                drawLine(texts.heirloom, strip, erase(strip));
                bottom = 0.843f;
            }
            RectF box = area(0.065f, 0.538f, 0.935f, bottom);
            int ink = erase(box, area(0, 0.5f, 0.092f, 0.578f), area(0.908f, 0.5f, 1, 0.578f)); // the corners have metal fittings
            drawRules(area(0.077f, 0.548f, 0.923f, Math.min(bottom, 0.89f) - 0.015f), ink, 0.068f, 0.028f);
        }
        return result;
    }

    private RectF area(float left, float top, float right, float bottom) {
        return new RectF(Math.round(left * width), Math.round(top * height), Math.round(right * width), Math.round(bottom * height));
    }

    // ------------------------------------------------------------------ erasing

    /**
     * The banners with the name and the types aren't at exactly the same height on all cards.
     *
     * @param left the part of the banner's width in which to look, as parts of the card's width
     * @param top where it can be, as parts of the card's height
     * @param innerTop what surely is on the banner
     * @return its top and bottom, or null
     */
    private float[] findBanner(float left, float right, float top, float bottom, float innerTop, float innerBottom) {
        // The original is exact enough: on a small image, a row more or less can leave a part of the letters
        float height = original.getHeight();
        int x = Math.round(left * original.getWidth()), y = Math.round(top * height);
        int w = Math.round(right * original.getWidth()) - x, h = Math.round(bottom * height) - y;
        int[] pixels = new int[w * h];
        original.getPixels(pixels, 0, w, x, y, w, h);

        // The most frequent colour there is the paper
        int from = Math.round((innerTop - top) * height), to = Math.round((innerBottom - top) * height), most = 0;
        int[] counts = new int[4096];
        for (int i = from * w; i < to * w; i++) {
            int similar = getSimilar(pixels[i]);
            if (++counts[similar] > counts[most])
                most = similar;
        }
        int red = 0, green = 0, blue = 0, n = Math.max(1, counts[most]);
        for (int i = from * w; i < to * w; i++) {
            if (getSimilar(pixels[i]) == most) {
                red += Color.red(pixels[i]);
                green += Color.green(pixels[i]);
                blue += Color.blue(pixels[i]);
            }
        }
        int paper = Color.rgb(red / n, green / n, blue / n);

        int[] rows = findRows(pixels, w, h, (from + to) / 2, paper);
        return rows[0] == rows[1] ? null : new float[] { top + rows[0] / height, top + rows[1] / height };
    }

    /** @return the first and the last row above and below the middle that have paper of this colour, except for a few */
    private static int[] findRows(int[] pixels, int w, int h, int middle, int paper) {
        int first = middle, last = middle, gap = 3;
        for (int y = middle; y >= 0 && first - y <= gap; y--) {
            if (isPaper(pixels, y, w, paper))
                first = y;
        }
        for (int y = middle; y < h && y - last <= gap; y++) {
            if (isPaper(pixels, y, w, paper))
                last = y;
        }
        return new int[] { first, last };
    }

    /** @return the same number for similar colours, 0 to 4095 */
    private static int getSimilar(int color) {
        return Color.red(color) / 16 * 256 + Color.green(color) / 16 * 16 + Color.blue(color) / 16;
    }

    private static boolean isPaper(int[] pixels, int y, int w, int paper) {
        int near = 0;
        for (int x = 0; x < w; x++) {
            if (difference(pixels[y * w + x], paper) < 32)
                near++;
        }
        return near > w * 0.25f;
    }

    /** Erases the text in an upright part of the image, see makePaper() */
    private int erase(RectF area, RectF... keep) {
        int w = Math.max(1, (int) area.width()), h = Math.max(1, (int) area.height());
        Bitmap part = Bitmap.createBitmap(image, (int) area.left, (int) area.top, w, h);
        for (RectF kept : keep)
            kept.offset(-area.left, -area.top);
        int[] ink = new int[1];
        canvas.drawBitmap(makePaper(part, step, ink, keep), area.left, area.top, copy);
        return ink[0];
    }

    /**
     * @param part a part of the card with text on paper
     * @param step see findPaper()
     * @param ink gets the colour for a new text there
     * @param keep what isn't text there
     * @return the paper in the places of the letters, transparent everywhere else
     */
    private static Bitmap makePaper(Bitmap part, int step, int[] ink, RectF... keep) {
        int w = part.getWidth(), h = part.getHeight();
        int[] pixels = new int[w * h];
        part.getPixels(pixels, 0, w, 0, 0, w, h);

        // First with a guess, then again without what are letters by this guess
        int[] behind = findPaper(pixels, w, h, 0.5f, 1, step);
        int darker = 0;
        for (int i = 0; i < pixels.length; i++) {
            if (difference(pixels[i], behind[i]) > LETTER_CONTRAST)
                darker += brightness(pixels[i]) < brightness(behind[i]) ? 1 : -1;
        }
        behind = findPaper(pixels, w, h, darker >= 0 ? 0.75f : 0.25f, 2, step);

        // The letters, with their blurred edges
        int[] letters = new int[(w + 1) * (h + 1)]; // how many are above and left of a pixel
        int dark = 0, light = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                boolean letter = difference(pixels[i], behind[i]) > LETTER_CONTRAST && !contains(keep, x, y);
                add(letters, x, y, w, letter ? 1 : 0);
                if (letter) {
                    int contrast = brightness(pixels[i]) - brightness(behind[i]);
                    if (contrast < -55)
                        dark++;
                    else if (contrast > 55)
                        light++;
                }
            }
        }
        ink[0] = dark >= light ? DARK_INK : LIGHT_INK;

        // Their places get the paper, as much lighter or darker as it is around them
        int[] red = new int[letters.length], green = new int[letters.length], blue = new int[letters.length], count = new int[letters.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = pixels[y * w + x], paper = behind[y * w + x];
                boolean free = Color.alpha(p) == 255 && sum(letters, x, y, LETTER_EDGE, w, h) == 0;
                add(red, x, y, w, free ? Color.red(p) - Color.red(paper) : 0);
                add(green, x, y, w, free ? Color.green(p) - Color.green(paper) : 0);
                add(blue, x, y, w, free ? Color.blue(p) - Color.blue(paper) : 0);
                add(count, x, y, w, free ? 1 : 0);
            }
        }
        int[] fill = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (sum(letters, x, y, LETTER_EDGE + 1, w, h) == 0 || contains(keep, x, y))
                    continue;
                int n = 12 + sum(count, x, y, PAPER_RADIUS, w, h), paper = behind[y * w + x];
                int alpha = sum(letters, x, y, LETTER_EDGE, w, h) > 0 ? 255 : 128;
                fill[y * w + x] = Color.argb(alpha, limit(Color.red(paper) + sum(red, x, y, PAPER_RADIUS, w, h) / n),
                        limit(Color.green(paper) + sum(green, x, y, PAPER_RADIUS, w, h) / n),
                        limit(Color.blue(paper) + sum(blue, x, y, PAPER_RADIUS, w, h) / n));
            }
        }
        return Bitmap.createBitmap(fill, w, h, Bitmap.Config.ARGB_8888);
    }

    private static boolean contains(RectF[] areas, int x, int y) {
        for (RectF area : areas) {
            if (area.contains(x, y))
                return true;
        }
        return false;
    }

    /**
     * The paper's colour can change from top to bottom, and from the edges to the middle, so it is put together from one
     * value for each row and one for each column.
     *
     * @param part which one of the sorted pixels of a row or a column is taken for paper. With dark letters it is a
     *             light one: the letters can fill more than half of a column.
     * @param rounds more are more exact
     * @param step 1 to look at all pixels of a row and of a column, 2 for every second one, which is faster
     * @return the colour of the paper for each pixel
     */
    private static int[] findPaper(int[] pixels, int w, int h, float part, int rounds, int step) {
        int[] paper = new int[w * h], histogram = new int[1024];
        for (int shift = 0; shift <= 16; shift += 8) {
            int[] rows = new int[h], columns = new int[w];
            for (int round = 0; round < rounds; round++) {
                for (int y = 0; y < h; y++) {
                    int low = histogram.length, high = 0;
                    for (int x = 0, i = y * w; x < w; x += step, i += step) {
                        int value = (pixels[i] >> shift & 255) - columns[x] + 512;
                        histogram[value]++;
                        low = Math.min(low, value);
                        high = Math.max(high, value);
                    }
                    rows[y] = getValue(histogram, low, (float) w / step * part) - 512;
                    Arrays.fill(histogram, low, high + 1, 0);
                }
                smooth(removeLines(rows, h / 14), rows, Math.max(1, h / 30));
                for (int x = 0; x < w; x++) {
                    int low = histogram.length, high = 0;
                    for (int y = 0, i = x; y < h; y += step, i += w * step) {
                        int value = (pixels[i] >> shift & 255) - rows[y] + 512;
                        histogram[value]++;
                        low = Math.min(low, value);
                        high = Math.max(high, value);
                    }
                    columns[x] = getValue(histogram, low, (float) h / step * part) - 512;
                    Arrays.fill(histogram, low, high + 1, 0);
                }
                smooth(removeLines(columns, w / 28), columns, Math.max(2, w / 40));
            }
            for (int y = 0, i = 0; y < h; y++) {
                for (int x = 0; x < w; x++, i++)
                    paper[i] |= limit(rows[y] + columns[x]) << shift;
            }
        }
        return paper;
    }

    /** @return the values without those that only a few neighbours have: they aren't paper, but a line or the stroke of a letter */
    private static int[] removeLines(int[] values, int radius) {
        int[] result = new int[values.length], near = new int[2 * radius + 1]; // near stays sorted while it moves along
        int n = 0;
        for (int i = -radius; i < values.length; i++) {
            if (i - radius - 1 >= 0) {
                int at = Arrays.binarySearch(near, 0, n, values[i - radius - 1]);
                n--;
                System.arraycopy(near, at + 1, near, at, n - at);
            }
            if (i + radius < values.length) {
                int at = Arrays.binarySearch(near, 0, n, values[i + radius]);
                at = at < 0 ? -at - 1 : at;
                System.arraycopy(near, at, near, at + 1, n - at);
                near[at] = values[i + radius];
                n++;
            }
            if (i >= 0)
                result[i] = near[n / 2];
        }
        return result;
    }

    private static void smooth(int[] values, int[] result, int radius) {
        for (int i = 0; i < values.length; i++) {
            int sum = 0, n = 0;
            for (int j = Math.max(0, i - radius); j <= Math.min(values.length - 1, i + radius); j++, n++)
                sum += values[j];
            result[i] = Math.round((float) sum / n);
        }
    }

    private static int limit(int value) {
        return Math.max(0, Math.min(255, value));
    }

    /** Adds the value of a pixel to a table of sums, which has a row and a column more than the image */
    private static void add(int[] table, int x, int y, int w, int value) {
        int i = (y + 1) * (w + 1) + x + 1;
        table[i] = table[i - 1] + table[i - w - 1] - table[i - w - 2] + value;
    }

    /** @return the sum of the values not further than the radius from a pixel, from a table of sums */
    private static int sum(int[] table, int x, int y, int radius, int w, int h) {
        int l = Math.max(0, x - radius), r = Math.min(w, x + radius + 1);
        int t = Math.max(0, y - radius) * (w + 1), b = Math.min(h, y + radius + 1) * (w + 1);
        return table[b + r] - table[t + r] - table[b + l] + table[t + l];
    }

    /** @return the value that this many are not above */
    private static int getValue(int[] histogram, float count) {
        return getValue(histogram, 0, count);
    }

    /** @param lowest there are none below it */
    private static int getValue(int[] histogram, int lowest, float count) {
        int seen = 0;
        for (int value = lowest; value < histogram.length; value++) {
            seen += histogram[value];
            if (seen > count)
                return value;
        }
        return histogram.length - 1;
    }

    private static int difference(int a, int b) {
        return Math.max(Math.abs(Color.red(a) - Color.red(b)), Math.max(Math.abs(Color.green(a) - Color.green(b)), Math.abs(Color.blue(a) - Color.blue(b))));
    }

    private static int brightness(int color) {
        return (Color.red(color) * 3 + Color.green(color) * 6 + Color.blue(color)) / 10;
    }

    // ------------------------------------------------------------------ writing

    /** @return a paint for names and types. The font of the cards only has Latin letters, small ones look like capitals. */
    private TextPaint titlePaint(String text, int color) {
        boolean latin = true;
        for (int i = 0; i < text.length(); i++)
            latin &= text.charAt(i) < 0x0400 || text.charAt(i) >= 0x2010 && text.charAt(i) < 0x2100;
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(latin ? titleFont : boldFont);
        paint.setColor(color);
        paint.setTextAlign(Paint.Align.CENTER);
        return paint;
    }

    /** One line in the middle, as large as it fits */
    private void drawLine(String text, RectF area, int color) {
        drawLine(text, area, 0.62f, color);
    }

    /** @param largest the size of the letters if the text is short, as a part of the area's height */
    private void drawLine(String text, RectF area, float largest, int color) {
        TextPaint paint = titlePaint(text, color);
        float size = area.height() * largest;
        paint.setTextSize(size);
        float needed = paint.measureText(text), space = area.width() * 0.98f;
        if (needed > space)
            paint.setTextSize(size * space / needed);
        Rect capital = new Rect();
        paint.getTextBounds("H", 0, 1, capital);
        canvas.drawText(text, area.centerX(), area.centerY() + capital.height() / 2f, paint);
    }

    /** The type of most sideways cards is on a ribbon across the upper right corner */
    private void drawRibbon(String type) {
        float x = width * 0.918f, y = height * 0.1326f;
        int w = Math.round(width * 0.165f), h = Math.round(width * 0.1f);
        Bitmap corner = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); // turned so that the ribbon is straight
        Canvas straight = new Canvas(corner);
        straight.translate(w / 2f, h / 2f);
        straight.rotate(-45);
        straight.translate(-x, -y);
        straight.drawBitmap(image, 0, 0, copy);

        // Its height differs a bit, too. In its middle, more than half is paper, which is lighter than the letters.
        int inner = w * 3 / 5, near = Math.round(width * 0.0125f);
        int[] pixels = new int[inner * h];
        corner.getPixels(pixels, 0, inner, w / 5, 0, inner, h);
        int[][] histograms = new int[3][256];
        for (int i = (h / 2 - near) * inner; i < (h / 2 + near) * inner; i++) {
            histograms[0][Color.red(pixels[i])]++;
            histograms[1][Color.green(pixels[i])]++;
            histograms[2][Color.blue(pixels[i])]++;
        }
        float light = 2 * near * inner * 0.72f;
        int[] rows = findRows(pixels, inner, h, h / 2, Color.rgb(getValue(histograms[0], light), getValue(histograms[1], light), getValue(histograms[2], light)));
        int top = rows[0] + 2, bottom = Math.min(rows[1] - 1, rows[0] + Math.round(width * 0.053f));
        if (bottom - top < width * 0.03f) {
            top = Math.round(h / 2f - width * 0.018f);
            bottom = Math.round(h / 2f + width * 0.018f);
        }
        int[] ink = new int[1];
        Bitmap paper = makePaper(Bitmap.createBitmap(corner, 0, top, w, bottom - top), step, ink);

        canvas.save();
        canvas.translate(x, y);
        canvas.rotate(45);
        canvas.translate(-w / 2f, -h / 2f);
        canvas.drawBitmap(paper, 0, top, copy);
        drawLine(type, new RectF(w * 0.05f, top, w * 0.95f, bottom), ink[0]);
        canvas.restore();
    }

    /**
     * The rules, as large as they fit
     * @param largest the size of the letters for short rules, as a part of the card's width
     */
    private void drawRules(RectF box, int color, float largest, float smallest) {
        List<CharSequence> parts = new ArrayList<CharSequence>(); // null for a line between them
        Pattern bold = getBoldPattern();
        String rules = INLINE_RULE.matcher(texts.rules).replaceAll("\n-\n");
        for (String line : rules.split("\n")) {
            line = line.trim();
            if (RULE.matcher(line).matches()) {
                if (!parts.isEmpty() && parts.get(parts.size() - 1) != null)
                    parts.add(null);
            } else if (!line.isEmpty()) {
                parts.add(line);
            }
        }
        if (!parts.isEmpty() && parts.get(parts.size() - 1) == null)
            parts.remove(parts.size() - 1);
        if (parts.isEmpty())
            return;

        // Rules that need all of the space upright cards have are a bit narrower, between the metal fittings in the corners
        float narrow = width > height ? 0 : width * 0.02f, wideHeight = narrow == 0 ? box.height() : 2 * (box.centerY() - 0.582f * height);
        List<StaticLayout> layouts = new ArrayList<StaticLayout>();
        float size = largest * width, total, left;
        for (; ; size *= 0.96f) {
            left = box.left;
            total = layOut(parts, layouts, bold, size, box.width(), color);
            if (total > wideHeight && narrow > 0) {
                left += narrow;
                total = layOut(parts, layouts, bold, size, box.width() - 2 * narrow, color);
            }
            if (total <= box.height() || size < smallest * width)
                break;
        }

        float y = box.centerY() - total / 2;
        Paint line = new Paint();
        line.setColor(color);
        for (StaticLayout layout : layouts) {
            if (layout == null) {
                canvas.drawRect(box.centerX() - box.width() * 0.4f, y + size * 0.32f, box.centerX() + box.width() * 0.4f, y + size * 0.32f + width * 0.006f, line);
                y += size * 0.7f;
            } else {
                canvas.save();
                canvas.translate(left, y);
                layout.draw(canvas);
                canvas.restore();
                y += layout.getHeight();
            }
            y += size * 0.12f;
        }
    }

    /** @return the height of all parts together */
    private float layOut(List<CharSequence> parts, List<StaticLayout> layouts, Pattern bold, float size, float width, int color) {
        layouts.clear();
        float total = size * 0.12f * (parts.size() - 1);
        for (CharSequence part : parts) {
            StaticLayout layout = part == null ? null : layOut(part.toString(), bold, size, (int) width, color);
            layouts.add(layout);
            total += layout == null ? size * 0.7f : layout.getHeight();
        }
        return total;
    }

    /** "+1 Card" and the like are bold, and larger if they are the whole line */
    private StaticLayout layOut(String text, Pattern bold, float size, int width, int color) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(textFont);
        paint.setColor(color);
        SpannableString line = new SpannableString(text);
        boolean large = false;
        Matcher matcher = bold.matcher(text);
        while (matcher.find()) {
            if (!COIN.matcher(matcher.group()).find()) // a coin has a span of its own
                line.setSpan(new FontSpan(boldFont), matcher.start(), matcher.end(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            large |= matcher.end() - matcher.start() == text.length();
        }
        matcher = COIN_WITH_SIGNS.matcher(text);
        while (matcher.find())
            line.setSpan(new CoinSpan(boldFont, matcher.group(1), matcher.group(2), matcher.group(3)), matcher.start(), matcher.end(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        paint.setTextSize(large ? size * 1.25f : size);
        return new StaticLayout(line, paint, width, Layout.Alignment.ALIGN_CENTER, 0.95f, 0, false);
    }

    private Pattern getBoldPattern() {
        List<String> phrases = new ArrayList<String>();
        for (int id : BOLD) {
            String[] parts = context.getString(id).split("%1\\$s", -1);
            if (parts.length == 2)
                phrases.add(Pattern.quote(parts[0]) + "\\d+" + Pattern.quote(parts[1]) + "(?!\\p{L})");
        }
        phrases.add("\\+" + COIN.pattern());
        phrases.add("\\+\\d+ \\p{Lu}\\p{L}+"); // Favors
        // The longer ones first: in some languages the plural starts like the singular
        java.util.Collections.sort(phrases, (a, b) -> b.length() - a.length());
        return Pattern.compile(android.text.TextUtils.join("|", phrases), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    private static class FontSpan extends StyleSpan {
        private final Typeface font;

        FontSpan(Typeface font) {
            super(Typeface.BOLD);
            this.font = font;
        }

        @Override
        public void updateDrawState(TextPaint paint) {
            paint.setTypeface(font);
        }

        @Override
        public void updateMeasureState(@NonNull TextPaint paint) {
            paint.setTypeface(font);
        }
    }

    /** A golden coin with its number, as the cards have them in their texts */
    private static class CoinSpan extends ReplacementSpan {
        private static final int GOLD = 0xFFE3BC45, EDGE = 0xFF8F6B1E, NUMBER = 0xFF16110E;
        private final Typeface font;
        private final String before, number, after;

        /**
         * @param coin its sign in the text
         * @param before a plus or a minus, or nothing
         * @param after a full stop or the like, or nothing
         */
        CoinSpan(Typeface font, String before, String coin, String after) {
            this.font = font;
            this.before = before;
            this.number = Strings.getCoinNumber(coin.charAt(0));
            this.after = after;
        }

        @Override
        public int getSize(@NonNull Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt metrics) {
            if (metrics != null)
                paint.getFontMetricsInt(metrics);
            Paint own = new Paint(paint);
            own.setTypeface(font);
            return Math.round(own.measureText(before) + paint.getTextSize() * 1.02f + paint.measureText(after));
        }

        @Override
        public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, @NonNull Paint paint) {
            Paint own = new Paint(paint);
            own.setTypeface(font); // the sign before it is bold
            canvas.drawText(before, x, y, own);
            x += own.measureText(before);

            float size = paint.getTextSize(), radius = size * 0.46f, centerX = x + size * 0.51f, centerY = y - size * 0.32f;
            canvas.drawText(after, x + size * 1.02f, y, paint);
            own.setColor(EDGE);
            canvas.drawCircle(centerX, centerY, radius, own);
            own.setColor(GOLD);
            canvas.drawCircle(centerX, centerY, radius * 0.88f, own);
            own.setColor(NUMBER);
            own.setTextAlign(Paint.Align.CENTER);
            own.setTextSize(size * (number.length() > 1 ? 0.62f : 0.82f));
            Rect bounds = new Rect();
            own.getTextBounds("0", 0, 1, bounds);
            canvas.drawText(number, centerX, centerY + bounds.height() / 2f, own);
        }
    }
}
