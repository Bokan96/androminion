package com.mehtank.androminion.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.RequiresApi;
import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;

/**
 * What went wrong when the app was closed by an error: a private file on this device, which the next start offers to
 * share. Nothing is sent by itself.
 */
public class ErrorReport {
    /** A chat app takes no longer texts; the start is what matters */
    private static final int MAX_LENGTH = 30000;
    /** When the app had ended the last time that offer() has looked */
    private static final String LAST_EXIT_PREF = "last_exit";

    private static File getFile(Context context) {
        return new File(context.getFilesDir(), "error_report.txt");
    }

    /** Keeps the error for the next start, in place of an earlier one. @return the report */
    static String save(Context context, Throwable error) {
        StringWriter trace = new StringWriter();
        error.printStackTrace(new PrintWriter(trace, true)); // with the kind of error and its causes
        String report = write(context, new Date(), trace.toString());
        try (FileOutputStream out = new FileOutputStream(getFile(context))) {
            out.write(report.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            // the app is closing anyway
        }
        return report;
    }

    private static String write(Context context, Date date, String error) {
        String report = "Cherry Realms " + getVersion(context) + ", Android " + Build.VERSION.RELEASE + " (" + Build.VERSION.SDK_INT + "), "
                + Build.MANUFACTURER + " " + Build.MODEL + "\n"
                + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(date) + "\n\n" + error;
        return report.length() > MAX_LENGTH ? report.substring(0, MAX_LENGTH) : report;
    }

    /**
     * Not every end of the app is an error that save() gets to see: Android also closes apps that hang or need too much
     * memory, and it remembers why.
     * @return the report about the last such end while the app was on the screen, each one only once, or null
     */
    @RequiresApi(Build.VERSION_CODES.R)
    private static String takeFromAndroid(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        long seen = prefs.getLong(LAST_EXIT_PREF, 0), newest = seen;
        String report = null;
        for (ApplicationExitInfo exit : context.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(null, 0, 10)) {
            newest = Math.max(newest, exit.getTimestamp());
            int reason = exit.getReason();
            boolean closed = reason == ApplicationExitInfo.REASON_CRASH_NATIVE || reason == ApplicationExitInfo.REASON_ANR
                    || reason == ApplicationExitInfo.REASON_CRASH && seen > 0
                    || exit.getImportance() <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
                    && (reason == ApplicationExitInfo.REASON_LOW_MEMORY || reason == ApplicationExitInfo.REASON_SIGNALED
                    || reason == ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE);
            if (closed && report == null && exit.getTimestamp() > seen)
                report = write(context, new Date(exit.getTimestamp()), exit + "\n\n" + getTrace(exit));
        }
        prefs.edit().putLong(LAST_EXIT_PREF, newest).apply();
        return report;
    }

    /** @return what Android has kept about it, as far as it is text */
    @RequiresApi(Build.VERSION_CODES.R)
    private static String getTrace(ApplicationExitInfo exit) {
        byte[] bytes = new byte[MAX_LENGTH];
        int length = 0;
        try (InputStream in = exit.getTraceInputStream()) {
            for (int read = 0; in != null && read >= 0 && length < bytes.length; read = in.read(bytes, length, bytes.length - length))
                length += read;
        } catch (IOException e) {
            // then without it
        }
        return new String(bytes, 0, length, StandardCharsets.ISO_8859_1).replaceAll("[^\\x20-\\x7e\\n]+", " ");
    }

    private static String getVersion(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return info.versionName + " (" + info.versionCode + ")";
        } catch (PackageManager.NameNotFoundException e) {
            return "?";
        }
    }

    private static String take(Context context) {
        File file = getFile(context);
        if (!file.exists())
            return null;
        byte[] bytes = new byte[(int) file.length()];
        int length = 0;
        try (FileInputStream in = new FileInputStream(file)) {
            for (int read = 0; read >= 0 && length < bytes.length; read = in.read(bytes, length, bytes.length - length))
                length += read;
        } catch (IOException e) {
            length = 0;
        }
        file.delete(); // so that it is offered only once
        return length == 0 ? null : new String(bytes, 0, length, StandardCharsets.UTF_8);
    }

    /** After an error, asks once whether to share the report. */
    public static void offer(Activity activity) {
        String report = take(activity);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            String other = takeFromAndroid(activity);
            report = report == null ? other : report;
        }
        share(activity, report);
    }

    private static void share(Activity activity, String report) {
        if (report == null)
            return;
        new AlertDialog.Builder(activity)
                .setTitle(R.string.error_report_title)
                .setMessage(R.string.error_report_text)
                .setPositiveButton(R.string.error_report_share, (dialog, which) -> activity.startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "Cherry Realms")
                                .putExtra(Intent.EXTRA_TEXT, report), activity.getString(R.string.error_report_share))))
                .setNegativeButton(R.string.error_report_dismiss, null)
                .setOnCancelListener(dialog -> SoundEffects.back(activity))
                .show();
    }
}
