package com.mehtank.androminion.util;

import java.util.Random;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.util.DisplayMetrics;
import android.util.TypedValue;

import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;

/**
 * The background of the game table, in the setting "Table": the colours of the theme, plain or with a subtle texture
 * of felt or wood on them. The textures are only light and shadow, so they take the colours of every theme. They are
 * made here, always the same, and repeat without a visible seam.
 */
public final class TableBackground {
    public static final String PLAIN = "plain", FELT = "felt", WOOD = "wood";

    /** Made the first time they are needed; they don't depend on the theme */
    private static Bitmap felt, wood;

    private TableBackground() {
    }

    /** @return the background of the table, as the settings say */
    public static Drawable get(Context context) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(R.attr.tableBackground, value, true);
        Drawable colours = ContextCompat.getDrawable(context, value.resourceId);
        String style = PreferenceManager.getDefaultSharedPreferences(context).getString("table_background", PLAIN);
        Bitmap texture = FELT.equals(style) ? getFelt() : WOOD.equals(style) ? getWood() : null;
        if (texture == null)
            return colours;
        BitmapDrawable tiles = new BitmapDrawable(context.getResources(), texture);
        tiles.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        return new LayerDrawable(new Drawable[] { colours, tiles });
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
