package com.mehtank.androminion.util;

import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.mehtank.androminion.activities.GameActivity;

/**
 * The game table covers the whole screen, also where the phone shows the clock and the battery. A swipe down from the
 * top edge shows those for a few seconds. All other screens keep them, see SystemBarPadding.
 */
public final class FullScreen {
    private FullScreen() {}

    public static void hideStatusBar(Window window) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { // else Android leaves the height of the camera black
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(lp);
        }
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(window, window.getDecorView());
        bars.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        bars.hide(WindowInsetsCompat.Type.statusBars());
    }

    /** A window as large as the screen decides about the clock itself: over the table, it leaves it hidden, too */
    public static void hideOverTable(Dialog dialog, Context context) {
        if (getGame(context) != null)
            hideStatusBar(dialog.getWindow());
    }

    /** @return the game that the context belongs to, or null */
    public static GameActivity getGame(Context context) {
        for (Context c = context; c instanceof ContextWrapper; c = ((ContextWrapper) c).getBaseContext()) {
            if (c instanceof GameActivity)
                return (GameActivity) c;
        }
        return null;
    }
}
