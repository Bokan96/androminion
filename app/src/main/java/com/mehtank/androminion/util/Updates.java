package com.mehtank.androminion.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import org.json.JSONException;
import org.json.JSONObject;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.preference.PreferenceManager;

import com.mehtank.androminion.BuildConfig;
import com.mehtank.androminion.R;

import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Keeps the app up to date without an app store: the relay (see relay/README.md) knows the newest release and sends
 * its APK, but only to the app, which sends the key UPDATE_KEY. The app looks once a day, and on request on the About
 * page; a newer version is downloaded, checked against its SHA-256 and installed. It is signed with the same key, so the
 * saved game and the settings stay. From Android 8 on, the app needs the permission to install apps, which it asks for
 * before the download, see start(). With it, Android 12 and later install the update without a question, see
 * installQuietly(); before that, Android's installer asks each time.
 */
public final class Updates {
    /** A release that the relay has */
    public static final class Release {
        public final String name;
        public final int code;
        public final long size;
        final String sha256;

        Release(String name, int code, long size, String sha256) {
            this.name = name;
            this.code = code;
            this.size = size;
            this.sha256 = sha256;
        }
    }

    public interface Listener {
        /**
         * On the main thread
         * @param newer the newer release, or null if this is the newest
         * @param error why it couldn't be checked, or null
         */
        void onResult(Release newer, String error);
    }

    private static final String TAG = "Updates";
    private static final long DAY_MS = 24 * 60 * 60 * 1000L;
    /** The release waiting for the permission to install apps, and since when, see start() and resume() */
    private static final String PREF_PENDING = "update_pending", PREF_PENDING_SINCE = "update_pending_since";
    private static final long PENDING_MS = 10 * 60 * 1000L;
    private static final String PREF_CHECKED = "update_checked", PREF_NAME = "update_name", PREF_CODE = "update_code",
            PREF_SIZE = "update_size", PREF_SHA = "update_sha256";
    private static final OkHttpClient HTTP = new OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS).build();

    private Updates() {
    }

    /** @return whether this build can look for updates: it knows the relay and its key */
    public static boolean available() {
        return !BuildConfig.RELAY_URL.isEmpty() && !BuildConfig.UPDATE_KEY.isEmpty();
    }

    /**
     * Once a day it asks the relay, otherwise it uses what the relay said last time; a newer release than this app
     * goes to the listener. Errors are quiet: the next day is another chance.
     */
    public static void checkDaily(Activity activity, Listener listener) {
        if (!available())
            return;
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        if (System.currentTimeMillis() - prefs.getLong(PREF_CHECKED, 0) < DAY_MS) {
            Release known = known(prefs);
            if (known != null && known.code > BuildConfig.VERSION_CODE)
                listener.onResult(known, null);
            return;
        }
        check(activity, (newer, error) -> {
            if (error == null)
                listener.onResult(newer, null);
        });
    }

    /** Asks the relay now */
    public static void check(Activity activity, Listener listener) {
        final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        new Thread(() -> {
            Release newer = null;
            String error = null;
            try {
                Release latest = latest();
                SharedPreferences.Editor edit = prefs.edit().putLong(PREF_CHECKED, System.currentTimeMillis());
                if (latest != null)
                    edit.putString(PREF_NAME, latest.name).putInt(PREF_CODE, latest.code).putLong(PREF_SIZE, latest.size)
                            .putString(PREF_SHA, latest.sha256);
                edit.apply();
                if (latest != null && latest.code > BuildConfig.VERSION_CODE)
                    newer = latest;
            } catch (IOException | JSONException e) {
                error = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            }
            final Release result = newer;
            final String problem = error;
            activity.runOnUiThread(() -> {
                if (!activity.isFinishing())
                    listener.onResult(result, problem);
            });
        }, "Update check").start();
    }

    private static Release known(SharedPreferences prefs) {
        int code = prefs.getInt(PREF_CODE, 0);
        String name = prefs.getString(PREF_NAME, null);
        if (code == 0 || name == null)
            return null;
        return new Release(name, code, prefs.getLong(PREF_SIZE, 0), prefs.getString(PREF_SHA, ""));
    }

    /** @return the relay's newest release, or null if it has none yet */
    private static Release latest() throws IOException, JSONException {
        Request request = new Request.Builder().url(BuildConfig.RELAY_URL + "/app/latest")
                .header("X-App-Key", BuildConfig.UPDATE_KEY).build();
        try (Response response = HTTP.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (response.code() == 404)
                return null;
            if (!response.isSuccessful() || body == null)
                throw new IOException("HTTP " + response.code());
            JSONObject json = new JSONObject(body.string());
            return new Release(json.getString("versionName"), json.getInt("versionCode"), json.getLong("size"),
                    json.getString("sha256"));
        }
    }

    /** Asks whether to update, with the release's size */
    public static void offer(Activity activity, Release release) {
        new AlertDialog.Builder(activity)
                .setMessage(activity.getString(R.string.update_available_size, release.name, Math.max(1, Math.round(release.size / 1e6))))
                .setPositiveButton(R.string.update_install, (dialog, which) -> start(activity, release))
                .setNegativeButton(R.string.update_later, null)
                .setOnCancelListener(dialog -> SoundEffects.back(activity)).show();
    }

    /**
     * Downloads and installs the release. Without the permission to install apps, Android's settings for it open
     * first, and when the player comes back with it, resume() starts the download.
     */
    public static void start(Activity activity, Release release) {
        if (mayInstall(activity))
            download(activity, release);
        else
            askToInstall(activity, release);
    }

    /** @return whether Android lets the app install apps; before Android 8 the installer itself asks */
    private static boolean mayInstall(Activity activity) {
        return Build.VERSION.SDK_INT < 26 || activity.getPackageManager().canRequestPackageInstalls();
    }

    /** Says why, then opens the setting. The release waits there, also if Android restarts the app meanwhile. */
    private static void askToInstall(Activity activity, Release release) {
        new AlertDialog.Builder(activity).setMessage(R.string.update_allow)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
                    prefs.edit().putInt(PREF_PENDING, release.code).putLong(PREF_PENDING_SINCE, System.currentTimeMillis()).apply();
                    try {
                        activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + activity.getPackageName())));
                    } catch (ActivityNotFoundException e) {
                        prefs.edit().remove(PREF_PENDING).apply();
                        Toast.makeText(activity, R.string.update_not_allowed, Toast.LENGTH_LONG).show();
                    }
                }).setNegativeButton(android.R.string.cancel, null)
                .setOnCancelListener(dialog -> SoundEffects.back(activity)).show();
    }

    /**
     * For the pages that offer updates, when they show again: coming back from the setting with the permission, the
     * download of the waiting release starts, without asking again. Without it, a note says why nothing happens.
     */
    public static void resume(Activity activity) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        int code = prefs.getInt(PREF_PENDING, 0);
        if (code == 0)
            return;
        long since = prefs.getLong(PREF_PENDING_SINCE, 0);
        prefs.edit().remove(PREF_PENDING).remove(PREF_PENDING_SINCE).apply();
        Release release = known(prefs);
        if (release == null || release.code != code || System.currentTimeMillis() - since > PENDING_MS)
            return;
        if (mayInstall(activity))
            download(activity, release);
        else
            Toast.makeText(activity, R.string.update_not_allowed, Toast.LENGTH_LONG).show();
    }

    /** Downloads the release while a bar shows how far it is, then installs it */
    public static void download(final Activity activity, final Release release) {
        final File file = new File(new File(activity.getCacheDir(), "updates"), "CherryRealms_" + release.code + ".apk");
        if (file.isFile() && file.length() == release.size && sha256(file).equalsIgnoreCase(release.sha256)) {
            install(activity, file, release);
            return;
        }
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad / 2);
        TextView text = new TextView(activity);
        text.setText(activity.getString(R.string.update_downloading, release.name));
        box.addView(text);
        final ProgressBar bar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        box.addView(bar);
        final Call call = HTTP.newCall(new Request.Builder().url(BuildConfig.RELAY_URL + "/app/apk/" + release.code)
                .header("X-App-Key", BuildConfig.UPDATE_KEY).build());
        final AlertDialog progress = new AlertDialog.Builder(activity).setView(box).setCancelable(false)
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> call.cancel()).show();

        new Thread(() -> {
            String error = null;
            try {
                file.getParentFile().mkdirs();
                try (Response response = call.execute()) {
                    ResponseBody body = response.body();
                    if (!response.isSuccessful() || body == null)
                        throw new IOException("HTTP " + response.code());
                    long total = body.contentLength() > 0 ? body.contentLength() : release.size;
                    try (InputStream in = body.byteStream(); OutputStream out = new FileOutputStream(file)) {
                        byte[] buffer = new byte[64 * 1024];
                        long done = 0;
                        int read, shown = -1;
                        while ((read = in.read(buffer)) > 0) {
                            out.write(buffer, 0, read);
                            done += read;
                            final int now = (int) (1000 * done / Math.max(1, total));
                            if (now != shown) {
                                shown = now;
                                activity.runOnUiThread(() -> bar.setProgress(now));
                            }
                        }
                    }
                }
                if (!sha256(file).equalsIgnoreCase(release.sha256)) {
                    file.delete();
                    error = activity.getString(R.string.update_damaged);
                }
            } catch (IOException e) {
                file.delete();
                error = call.isCanceled() ? "" : activity.getString(R.string.update_download_failed,
                        e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
            }
            final String problem = error;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing())
                    return;
                progress.dismiss();
                if (problem == null)
                    install(activity, file, release);
                else if (!problem.isEmpty())
                    Toast.makeText(activity, problem, Toast.LENGTH_LONG).show();
            });
        }, "Update download").start();
    }

    /** The permission was asked for before the download; if it was taken back meanwhile, it is asked for again */
    private static void install(Activity activity, File file, Release release) {
        if (!mayInstall(activity))
            askToInstall(activity, release);
        else if (Build.VERSION.SDK_INT >= 31)
            installQuietly(activity, file, release);
        else
            openInstaller(activity, file);
    }

    /**
     * Without a question: Android allows this to an app that updates itself and has the permission to install apps. It closes the app for that, and
     * UpdatedReceiver then says that the new version is there. If Android wants to ask after all, its question opens,
     * and if this way fails, its installer does.
     */
    @RequiresApi(31)
    private static void installQuietly(Activity activity, File file, Release release) {
        final Context app = activity.getApplicationContext();
        final AlertDialog note = new AlertDialog.Builder(activity).setCancelable(false)
                .setMessage(activity.getString(R.string.update_installing, release.name)).show();
        final String action = app.getPackageName() + ".INSTALL_STATUS";
        final BroadcastReceiver status = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent result) {
                int code = result.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
                if (note.isShowing() && !activity.isDestroyed())
                    note.dismiss();
                if (code == PackageInstaller.STATUS_PENDING_USER_ACTION) { // the answer comes here, too
                    Intent question = result.getParcelableExtra(Intent.EXTRA_INTENT);
                    if (question != null)
                        activity.startActivity(question);
                    return;
                }
                app.unregisterReceiver(this);
                if (code != PackageInstaller.STATUS_SUCCESS && code != PackageInstaller.STATUS_FAILURE_ABORTED) {
                    Log.w(TAG, "Not installed: " + result.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
                    if (!activity.isDestroyed())
                        openInstaller(activity, file);
                }
            }
        };
        ContextCompat.registerReceiver(app, status, new IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED);
        new Thread(() -> {
            PackageInstaller installer = app.getPackageManager().getPackageInstaller();
            int id = 0;
            try {
                PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(app.getPackageName());
                params.setSize(file.length());
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                id = installer.createSession(params);
                try (PackageInstaller.Session session = installer.openSession(id)) {
                    try (InputStream in = new FileInputStream(file); OutputStream out = session.openWrite("app", 0, file.length())) {
                        byte[] buffer = new byte[64 * 1024];
                        int read;
                        while ((read = in.read(buffer)) > 0)
                            out.write(buffer, 0, read);
                        session.fsync(out);
                    }
                    session.commit(PendingIntent.getBroadcast(app, id, new Intent(action).setPackage(app.getPackageName()),
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE).getIntentSender());
                }
            } catch (IOException | RuntimeException e) {
                Log.w(TAG, "Can't install", e);
                if (id != 0) {
                    try {
                        installer.abandonSession(id);
                    } catch (RuntimeException gone) {
                        Log.w(TAG, "The session is over", gone);
                    }
                }
                activity.runOnUiThread(() -> {
                    app.unregisterReceiver(status);
                    if (activity.isDestroyed())
                        return;
                    note.dismiss();
                    openInstaller(activity, file);
                });
            }
        }, "Update installation").start();
    }

    /** Once a release is installed, its file isn't needed any more */
    static void removeDownloads(Context context) {
        File[] files = new File(context.getCacheDir(), "updates").listFiles();
        for (File file : files == null ? new File[0] : files)
            file.delete();
    }

    /**
     * Android's installer replaces the app, after its own question.
     */
    private static void openInstaller(Activity activity, File file) {
        Uri uri = FileProvider.getUriForFile(activity, activity.getPackageName() + ".updates", file);
        Intent intent = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            activity.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(activity, activity.getString(R.string.update_download_failed, e.getMessage()), Toast.LENGTH_LONG).show();
        }
    }

    private static String sha256(File file) {
        try (InputStream in = new FileInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) > 0)
                digest.update(buffer, 0, read);
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest())
                hex.append(String.format(Locale.ROOT, "%02x", b));
            return hex.toString();
        } catch (IOException | NoSuchAlgorithmException e) {
            return "";
        }
    }
}
