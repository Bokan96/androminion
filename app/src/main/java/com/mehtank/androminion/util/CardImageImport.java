package com.mehtank.androminion.util;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.preference.PreferenceManager;

/**
 * Unpacks a zip with card pictures into the folder where CardImages looks for them, and empties that folder again. It
 * works in the background and goes on when the settings are closed or the device is rotated.
 *
 * After an import the cards have the style Images. Only pictures with the name of a card are taken, see
 * CardImages.getFileNames(), from any folder in the zip.
 */
public final class CardImageImport {
    private static final String TAG = "CardImageImport";

    /** Larger ones would take too much memory, and no card needs them */
    private static final int MAX_BYTES = 10 << 20, MAX_PIXELS = 2048;

    /** Everything on the main thread */
    public interface Listener {
        /** @param count how many pictures have been imported so far */
        void onProgress(int count);

        /** @param failed the zip couldn't be read to its end, or there was no space left */
        void onImported(int count, boolean failed);

        void onRemoved();
    }

    private interface Result {
        void tell(Listener listener);
    }

    private static final Handler main = new Handler(Looper.getMainLooper());
    private static Listener listener;
    private static Runnable whenDone;
    /** What the listener doesn't know yet, e.g. because the app was in the background */
    private static Result result;
    private static boolean running;
    private static int progress;

    private CardImageImport() {
    }

    /** Main thread. If something was done while there was no listener, this one is told. @param listener null for none */
    public static void setListener(Listener listener) {
        CardImageImport.listener = listener;
        main.post(CardImageImport::tellResult); // not while the settings are still being started
    }

    private static void tellResult() {
        if (listener == null || result == null)
            return;
        Result news = result;
        result = null;
        news.tell(listener);
    }

    private static void finish(Result result) {
        running = false;
        CardImageImport.result = result;
        tellResult();
        if (whenDone != null)
            whenDone.run();
    }

    /** Main thread. @param whenDone runs after every import and removal, for a game that is on the screen; null for none */
    public static void setWhenDone(Runnable whenDone) {
        CardImageImport.whenDone = whenDone;
    }

    /** Main thread. @return whether an import or a removal is still going on */
    public static boolean isRunning() {
        return running;
    }

    /** Main thread. @return how many pictures the import that is going on has taken so far */
    public static int getProgress() {
        return progress;
    }

    /** Main thread */
    public static void start(Context context, Uri zip) {
        if (running)
            return;
        running = true;
        progress = 0;
        final Context app = context.getApplicationContext();
        new Thread(() -> {
            int[] count = { 0 };
            boolean failed = false;
            try (InputStream in = app.getContentResolver().openInputStream(zip)) {
                if (in == null)
                    throw new IOException("The file can't be opened");
                unpack(app, in, count);
            } catch (IOException | RuntimeException e) { // a file provider can throw anything
                Log.w(TAG, "Import stopped after " + count[0] + " pictures", e);
                failed = true;
            }
            CardImages.reload();
            final boolean stopped = failed;
            main.post(() -> {
                if (count[0] > 0)
                    PreferenceManager.getDefaultSharedPreferences(app).edit().putString("viewstyle", "viewstyle-images").apply();
                finish(settings -> settings.onImported(count[0], stopped));
            });
        }, "Card picture import").start();
    }

    /** Main thread. Deletes the pictures in the folder, but no other files */
    public static void removeAll(Context context) {
        if (running)
            return;
        running = true;
        final Context app = context.getApplicationContext();
        new Thread(() -> {
            File folder = CardImages.getFolder(app);
            if (folder != null) {
                for (String name : CardImages.getFileNames(app)) {
                    for (String type : CardImages.TYPES)
                        new File(folder, name + type).delete();
                }
            }
            CardImages.reload();
            main.post(() -> finish(Listener::onRemoved));
        }, "Card picture removal").start();
    }

    /** @param count [0] goes up with every picture, so that it is right after an error, too */
    private static void unpack(Context context, InputStream in, int[] count) throws IOException {
        File folder = CardImages.getFolder(context);
        if (folder == null)
            throw new IOException("There is no folder for the pictures");
        Set<String> cards = CardImages.getFileNames(context);
        ZipInputStream zip = new ZipInputStream(in);
        ZipEntry entry;
        while ((entry = zip.getNextEntry()) != null) {
            // Only the name of the file counts, so that nothing can be written outside the folder
            String file = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
            String type = getType(file);
            if (entry.isDirectory() || type == null)
                continue;
            String name = file.substring(0, file.length() - type.length());
            if (!cards.contains(name))
                continue;
            byte[] picture = read(zip);
            if (picture == null || !isPicture(picture))
                continue;
            save(folder, file, picture);
            for (String other : CardImages.TYPES) { // the new picture replaces an old one of the other type
                if (!other.equals(type))
                    new File(folder, name + other).delete();
            }
            final int now = ++count[0];
            main.post(() -> {
                progress = now;
                if (listener != null)
                    listener.onProgress(now);
            });
        }
    }

    private static String getType(String file) {
        for (String type : CardImages.TYPES) {
            if (file.endsWith(type))
                return type;
        }
        return null;
    }

    /** @return the content of the zip's current file, or null if it is too large */
    private static byte[] read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 16);
        byte[] buffer = new byte[1 << 14];
        int length;
        while ((length = in.read(buffer)) > 0) {
            if (out.size() + length > MAX_BYTES)
                return null;
            out.write(buffer, 0, length);
        }
        return out.toByteArray();
    }

    private static boolean isPicture(byte[] picture) {
        BitmapFactory.Options size = new BitmapFactory.Options();
        size.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(picture, 0, picture.length, size);
        return size.outWidth > 0 && size.outHeight > 0 && size.outWidth <= MAX_PIXELS && size.outHeight <= MAX_PIXELS;
    }

    /** Under another name first, so that there is never half a picture under the card's name */
    private static void save(File folder, String file, byte[] picture) throws IOException {
        File part = new File(folder, file + ".part");
        try {
            try (FileOutputStream out = new FileOutputStream(part)) {
                out.write(picture);
            }
            if (!part.renameTo(new File(folder, file)))
                throw new IOException("Can't write " + file);
        } finally {
            part.delete(); // only there after an error
        }
    }
}
