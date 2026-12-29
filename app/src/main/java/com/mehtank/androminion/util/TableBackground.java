package com.mehtank.androminion.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.util.DisplayMetrics;
import android.util.TypedValue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;

/**
 * The background of the game table, in the setting "Table": the colours of the theme, plain or with a subtle texture
 * of felt, wood, stone or damask on them. The textures are only light and shadow, so they take the colours of every theme. They are
 * made here, always the same, and repeat without a visible seam. With "Random", every new game gets one of them.
 */
public final class TableBackground {
    public static final String PLAIN = "plain", FELT = "felt", WOOD = "wood", STONE = "stone", DAMASK = "damask", RANDOM = "random";

    /** What "Random" chooses from */
    private static final String[] TEXTURES = { FELT, WOOD, STONE, DAMASK };

    private static final String PREF = "table_background";
    /** The one that "Random" has chosen for this game */
    private static final String PREF_DRAWN = "table_background_drawn";

    /** Made the first time they are needed; they don't depend on the theme */
    private static Bitmap felt, wood, stone, damask;

    private TableBackground() {
    }

    /** @return the background of the table, as the settings say */
    public static Drawable get(Context context) {
        return get(context, getStyle(PreferenceManager.getDefaultSharedPreferences(context)), 1);
    }

    /** @return the table that is shown: with "Random", the one of this game */
    private static String getStyle(SharedPreferences prefs) {
        String style = prefs.getString(PREF, PLAIN);
        return RANDOM.equals(style) ? prefs.getString(PREF_DRAWN, FELT) : style;
    }

    /** With "Random", a new game gets another table than the last one. A game that continues keeps its table. */
    public static void startGame(Context context) {
        if (RANDOM.equals(PreferenceManager.getDefaultSharedPreferences(context).getString(PREF, PLAIN)))
            drawAnother(context);
    }

    /** Chooses the table for "Random", but not the one that is shown now */
    public static void drawAnother(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        List<String> styles = new ArrayList<String>(Arrays.asList(TEXTURES));
        styles.remove(getStyle(prefs));
        prefs.edit().putString(PREF_DRAWN, styles.get(new Random().nextInt(styles.size()))).apply();
    }

    /**
     * @param style one of the values of the setting; "Random" shows a strip of each table that it chooses from
     * @param scale 1 as on the table, less for a preview, which shows more of the pattern
     */
    public static Drawable get(Context context, String style, float scale) {
        if (RANDOM.equals(style)) {
            Drawable[] tables = new Drawable[TEXTURES.length];
            for (int i = 0; i < tables.length; i++)
                tables[i] = get(context, TEXTURES[i], scale);
            TypedValue line = new TypedValue();
            context.getTheme().resolveAttribute(R.attr.tableMutedTextColor, line, true);
            return new Strips(tables, line.data, context.getResources().getDisplayMetrics().density);
        }
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(R.attr.tableBackground, value, true);
        Drawable colours = ContextCompat.getDrawable(context, value.resourceId);
        Bitmap texture = getTexture(style);
        if (texture == null)
            return colours;
        BitmapDrawable tiles = new BitmapDrawable(context.getResources(), texture);
        tiles.setTargetDensity(Math.round(context.getResources().getDisplayMetrics().densityDpi * scale));
        tiles.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        return new LayerDrawable(new Drawable[] { colours, tiles });
    }

    private static Bitmap getTexture(String style) {
        switch (style) {
            case FELT:
                return getFelt();
            case WOOD:
                return getWood();
            case STONE:
                return getStone();
            case DAMASK:
                return getDamask();
            default:
                return null;
        }
    }

    /** Slanted strips of several tables next to each other, with a thin line in between */
    private static class Strips extends Drawable {
        private static final float SLANT = 0.3f;
        private final Drawable[] tables;
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path strip = new Path();

        Strips(Drawable[] tables, int lineColor, float lineWidth) {
            this.tables = tables;
            line.setColor(lineColor);
            line.setStrokeWidth(lineWidth);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            float lean = SLANT * b.height() / 2, width = (float) b.width() / tables.length;
            for (int i = 0; i < tables.length; i++) {
                float from = i == 0 ? b.left - lean : b.left + i * width, to = i == tables.length - 1 ? b.right + lean : b.left + (i + 1) * width;
                strip.reset();
                strip.moveTo(from + lean, b.top);
                strip.lineTo(to + lean, b.top);
                strip.lineTo(to - lean, b.bottom);
                strip.lineTo(from - lean, b.bottom);
                strip.close();
                canvas.save();
                canvas.clipPath(strip);
                tables[i].setBounds(b);
                tables[i].draw(canvas);
                canvas.restore();
                if (i > 0)
                    canvas.drawLine(from + lean, b.top, from - lean, b.bottom, line);
            }
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.OPAQUE;
        }
    }

    // ------------------------------------------------------------------ felt

    private static final int FELT_SIZE = 256, FIBRES = 900;

    /** A fine, soft grain, short fibres lying in all directions, and large patches that are a little lighter */
    private static synchronized Bitmap getFelt() {
        if (felt != null)
            return felt;
        Random random = new Random(7);
        int size = FELT_SIZE;
        float[] fine = blur(white(size, size, random), size, size);
        float[] soft = blur(fine, size, size);
        float[] patches = noise(size, size, 64, 64, random);
        float[] fibres = new float[size * size];
        for (int n = 0; n < FIBRES; n++) {
            int x = random.nextInt(size), y = random.nextInt(size), length = 3 + random.nextInt(6);
            double angle = random.nextDouble() * Math.PI;
            float value = random.nextFloat() * 2 - 1;
            for (int k = 0; k < length; k++) {
                int fx = wrap((int) (x + k * Math.cos(angle)), size), fy = wrap((int) (y + k * Math.sin(angle)), size);
                fibres[fy * size + fx] += value;
            }
        }
        fibres = blur(fibres, size, size);
        int[] pixels = new int[size * size];
        for (int i = 0; i < pixels.length; i++)
            pixels[i] = shade(1.0f * fine[i] + 1.1f * soft[i] + 0.25f * patches[i] + 0.5f * fibres[i], 20);
        // Twice as large as the screen's pixels, like the threads of a cloth
        felt = makeBitmap(pixels, size, size, DisplayMetrics.DENSITY_MEDIUM * 3 / 2);
        return felt;
    }

    // ------------------------------------------------------------------ wood

    private static final int WOOD_WIDTH = 360, PLANK = 64, PLANKS = 4;

    /** Planks across the table, each with its own grain and tone, with a thin gap between them and some joints */
    private static synchronized Bitmap getWood() {
        if (wood != null)
            return wood;
        Random random = new Random(11);
        int width = WOOD_WIDTH, height = PLANK * PLANKS;
        int[] pixels = new int[width * height];
        float[] fibres = noise(width, height, 60, 2, random);
        float[] fine = blur(white(width, height, random), width, height);
        for (int p = 0; p < PLANKS; p++) {
            float tone = (random.nextFloat() - 0.5f) * 0.5f;
            float phase = random.nextFloat();
            float spacing = 5 + random.nextFloat() * 2.5f;
            // How the grain bends along the plank, and a little across it
            float[] bend = noise(width, PLANK, 90, PLANK, random);
            float[] wobble = noise(width, PLANK, 30, 16, random);
            int joint = p % 2 == 0 ? -1 : 40 + random.nextInt(width - 80);
            for (int y = 0; y < PLANK; y++) {
                for (int x = 0; x < width; x++) {
                    int i = (p * PLANK + y) * width + x;
                    int j = y * width + x;
                    float t = (y + 9 * bend[j] + 2 * wobble[j]) / spacing + phase;
                    float line = 0.5f + 0.5f * (float) Math.sin(2 * Math.PI * t);
                    float v = tone - 0.9f * (float) Math.pow(1 - line, 4) + 0.3f * fibres[i] + 0.26f * fine[i];
                    // The gap between two planks, lighter just below it, and the joint where a plank ends
                    if (y == 0)
                        v = -1.7f;
                    else if (y == 1)
                        v += 0.5f;
                    if (x == joint)
                        v = -1.5f;
                    else if (x == joint + 1)
                        v += 0.4f;
                    pixels[i] = shade(v, 34);
                }
            }
        }
        // Larger than the screen's pixels, so that the planks are a few centimetres wide
        wood = makeBitmap(pixels, width, height, DisplayMetrics.DENSITY_MEDIUM);
        return wood;
    }

    // ------------------------------------------------------------------ stone

    private static final int STONE_WIDTH = 384, COURSE = 56, COURSES = 4;

    /** Hewn blocks like in the wall of a castle, each with its own tone, light at the top left and dark at the bottom right */
    private static synchronized Bitmap getStone() {
        if (stone != null)
            return stone;
        Random random = new Random(5);
        int width = STONE_WIDTH, height = COURSE * COURSES;
        int[] pixels = new int[width * height];
        float[] fine = blur(white(width, height, random), width, height);
        float[] rough = noise(width, height, 12, 8, random), stains = noise(width, height, 48, 28, random);
        float[] edges = noise(width, height, 16, 8, random);
        for (int c = 0; c < COURSES; c++) {
            // The joints of this course, not above those of the one below it, and the tone of each block
            int blocks = 4, step = width / blocks, shift = c % 2 == 0 ? 0 : step / 2;
            int[] joints = new int[blocks];
            float[] tones = new float[blocks];
            for (int b = 0; b < blocks; b++) {
                joints[b] = shift + b * step + random.nextInt(step / 3) - step / 6;
                tones[b] = (random.nextFloat() - 0.5f) * 0.8f;
            }
            for (int x = 0; x < width; x++) {
                int block = 0, left = width, right = width;
                for (int b = 0; b < blocks; b++) {
                    int distance = wrap(x - joints[b], width);
                    if (distance < left) {
                        left = distance;
                        block = b;
                    }
                    right = Math.min(right, wrap(joints[b] - x, width));
                }
                for (int y = 0; y < COURSE; y++) {
                    int i = (c * COURSE + y) * width + x;
                    float uneven = 1.2f * edges[i];
                    float toLight = Math.min(left, y) + uneven, toDark = Math.min(right, COURSE - y) + uneven;
                    float corner = (float) Math.hypot(Math.max(0, 7 - Math.min(left, right)), Math.max(0, 7 - Math.min(y, COURSE - y)));
                    float v = tones[block] + 0.35f * rough[i] + 0.35f * stains[i] + 0.5f * fine[i];
                    if (Math.min(toLight, toDark) < 1.6f || corner > 7.5f)
                        v = -1.7f + 0.3f * fine[i]; // the mortar
                    else if (toLight < 3.6f)
                        v += 0.55f;
                    else if (toDark < 4.2f)
                        v -= 0.55f;
                    pixels[i] = shade(v, 30);
                }
            }
        }
        stone = makeBitmap(pixels, width, height, DisplayMetrics.DENSITY_MEDIUM);
        return stone;
    }

    // ------------------------------------------------------------------ damask

    private static final int DAMASK_WIDTH = 220, DAMASK_HEIGHT = 320;

    /** A woven cloth with a pattern in its own colour: a net of pointed ovals, with a lily in each of them */
    private static synchronized Bitmap getDamask() {
        if (damask != null)
            return damask;
        int width = DAMASK_WIDTH, height = DAMASK_HEIGHT;
        Bitmap pattern = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(pattern);
        // One in the middle and one at each corner, which are halves and quarters of the same
        float[][] centers = { { 0.5f, 0.5f }, { 0, 0 }, { 1, 0 }, { 0, 1 }, { 1, 1 } };
        for (float[] center : centers) {
            canvas.save();
            canvas.translate(center[0] * width, center[1] * height);
            drawOrnament(canvas, width, height);
            canvas.restore();
        }
        int[] pixels = new int[width * height];
        pattern.getPixels(pixels, 0, width, 0, 0, width, height);
        float[] fine = blur(white(width, height, new Random(3)), width, height);
        for (int i = 0; i < pixels.length; i++) {
            float shape = Color.alpha(pixels[i]) / 255f;
            // The threads lie across in the pattern and upright around it, so they catch the light differently
            float thread = (shape > 0.5f ? i / width : i % width) % 2 == 0 ? 0.12f : -0.12f;
            pixels[i] = shade(-0.35f + 1.05f * shape + thread + 0.3f * fine[i], 26);
        }
        damask = makeBitmap(pixels, width, height, DisplayMetrics.DENSITY_MEDIUM * 2);
        return damask;
    }

    /** One pointed oval as large as the bitmap, around the point (0, 0) */
    private static void drawOrnament(Canvas canvas, float width, float height) {
        float w = width / 2, h = height / 2;
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(Color.WHITE);
        fill.setColor(Color.WHITE);
        for (int side = -1; side <= 1; side += 2) {
            canvas.save();
            canvas.scale(side, 1);
            // The net: a wide band with a thin line inside it
            line.setStrokeWidth(7);
            canvas.drawPath(oval(w, h), line);
            line.setStrokeWidth(2);
            canvas.drawPath(oval(w * 0.84f, h * 0.84f), line);
            // The lily: half of the middle leaf, a leaf that curls outwards, and one that hangs down
            Path leaf = new Path();
            leaf.moveTo(0, -0.62f * h);
            leaf.cubicTo(0.06f * w, -0.46f * h, 0.26f * w, -0.34f * h, 0.2f * w, -0.16f * h);
            leaf.cubicTo(0.16f * w, -0.04f * h, 0.07f * w, 0, 0.06f * w, 0.08f * h);
            leaf.lineTo(0, 0.08f * h);
            leaf.close();
            canvas.drawPath(leaf, fill);
            Path curl = new Path();
            curl.moveTo(0.1f * w, 0.08f * h);
            curl.cubicTo(0.14f * w, -0.08f * h, 0.34f * w, -0.3f * h, 0.52f * w, -0.2f * h);
            curl.cubicTo(0.66f * w, -0.12f * h, 0.6f * w, 0.02f * h, 0.47f * w, 0);
            curl.cubicTo(0.53f * w, -0.05f * h, 0.5f * w, -0.12f * h, 0.42f * w, -0.1f * h);
            curl.cubicTo(0.3f * w, -0.07f * h, 0.24f * w, 0, 0.2f * w, 0.08f * h);
            curl.close();
            canvas.drawPath(curl, fill);
            Path foot = new Path();
            foot.moveTo(0.05f * w, 0.2f * h);
            foot.cubicTo(0.16f * w, 0.18f * h, 0.36f * w, 0.24f * h, 0.36f * w, 0.36f * h);
            foot.cubicTo(0.26f * w, 0.28f * h, 0.14f * w, 0.3f * h, 0, 0.58f * h);
            foot.lineTo(0, 0.2f * h);
            foot.close();
            canvas.drawPath(foot, fill);
            canvas.drawRect(0, 0.115f * h, 0.24f * w, 0.165f * h, fill);
            canvas.restore();
        }
    }

    /** @return the right half of a pointed oval, from its top to its bottom; several of them next to each other touch */
    private static Path oval(float w, float h) {
        Path path = new Path();
        path.moveTo(0, -h);
        path.cubicTo(0, -0.62f * h, w, -0.42f * h, w, 0);
        path.cubicTo(w, 0.42f * h, 0, 0.62f * h, 0, h);
        return path;
    }

    // ------------------------------------------------------------------ helpers

    /** @return light (v > 0) or shadow (v < 0), at most this opaque */
    private static int shade(float v, int strength) {
        int alpha = Math.min(255, Math.round(Math.abs(v) * strength));
        return v >= 0 ? Color.argb(alpha, 255, 255, 255) : Color.argb(alpha, 0, 0, 0);
    }

    private static Bitmap makeBitmap(int[] pixels, int width, int height, int density) {
        Bitmap bitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888);
        bitmap.setDensity(density); // drawn larger on screens with a higher density
        return bitmap;
    }

    /** @return a random value from -1 to 1 for each pixel */
    private static float[] white(int width, int height, Random random) {
        float[] values = new float[width * height];
        for (int i = 0; i < values.length; i++)
            values[i] = random.nextFloat() * 2 - 1;
        return values;
    }

    /** @return the average of each pixel and its eight neighbours, wrapping around the edges */
    private static float[] blur(float[] values, int width, int height) {
        float[] out = new float[values.length];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                float sum = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++)
                        sum += values[((y + dy + height) % height) * width + (x + dx + width) % width];
                }
                out[y * width + x] = sum / 9;
            }
        }
        return out;
    }

    /**
     * @return smooth noise from -1 to 1 that repeats across the edges: random values on a grid of cells, which must fit
     * into the size a whole number of times, smoothly blended in between
     */
    private static float[] noise(int width, int height, int cellWidth, int cellHeight, Random random) {
        int columns = Math.max(1, width / cellWidth), rows = Math.max(1, height / cellHeight);
        float[] grid = new float[columns * rows];
        for (int i = 0; i < grid.length; i++)
            grid[i] = random.nextFloat() * 2 - 1;
        float[] out = new float[width * height];
        for (int y = 0; y < height; y++) {
            float gy = y * rows / (float) height;
            int y0 = (int) gy, y1 = (y0 + 1) % rows;
            float fy = smooth(gy - y0);
            for (int x = 0; x < width; x++) {
                float gx = x * columns / (float) width;
                int x0 = (int) gx, x1 = (x0 + 1) % columns;
                float fx = smooth(gx - x0);
                float top = grid[y0 * columns + x0] * (1 - fx) + grid[y0 * columns + x1] * fx;
                float bottom = grid[y1 * columns + x0] * (1 - fx) + grid[y1 * columns + x1] * fx;
                out[y * width + x] = top * (1 - fy) + bottom * fy;
            }
        }
        return out;
    }

    private static int wrap(int value, int size) {
        return (value % size + size) % size;
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }
}
