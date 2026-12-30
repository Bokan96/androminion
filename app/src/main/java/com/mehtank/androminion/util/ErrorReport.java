package com.mehtank.androminion.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import com.mehtank.androminion.R;

/**
 * What went wrong when the app was closed by an error: a private file on this device, which the next start offers to
 * share. Nothing is sent by itself.
 */
public class ErrorReport {
    /** A chat app takes no longer texts; the start is what matters */
    private static final int MAX_LENGTH = 30000;

    private static File getFile(Context context) {
        return new File(context.getFilesDir(), "error_report.txt");
    }

    /** Keeps the error for the next start, in place of an earlier one. @return the report */
    static String save(Context context, Throwable error) {
        StringWriter trace = new StringWriter();
        error.printStackTrace(new PrintWriter(trace, true)); // with the kind of error and its causes
        String report = "Androminion " + getVersion(context) + ", Android " + Build.VERSION.RELEASE + " (" + Build.VERSION.SDK_INT + "), "
                + Build.MANUFACTURER + " " + Build.MODEL + "\n"
                + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date()) + "\n\n" + trace;
        if (report.length() > MAX_LENGTH)
            report = report.substring(0, MAX_LENGTH);
        try (FileOutputStream out = new FileOutputStream(getFile(context))) {
            out.write(report.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            // the app is closing anyway
        }
        return report;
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
        if (report == null)
            return;
        new AlertDialog.Builder(activity)
                .setTitle(R.string.error_report_title)
                .setMessage(R.string.error_report_text)
                .setPositiveButton(R.string.error_report_share, (dialog, which) -> activity.startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "Androminion")
                                .putExtra(Intent.EXTRA_TEXT, report), activity.getString(R.string.error_report_share))))
                .setNegativeButton(R.string.error_report_dismiss, null)
                .setOnCancelListener(dialog -> SoundEffects.back(activity))
                .show();
    }
}
