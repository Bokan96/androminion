package com.mehtank.androminion.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Color;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.Fonts;

/**
 * The victory points in a player's row. When they change, the difference first shows next to them, e.g. "+6". Then the
 * symbol with the number grows and counts to the new points while the difference counts down to 0, and after that the row is as before.
 * Points that come meanwhile are added. Nothing moves when the system turns animations off.
 */
class VpChange {
    private static final long HOLD_MS = 550, COUNT_MS = 650, GROW_MS = 160, SHRINK_MS = 260;
    private static final float BIG = 1.3f;

    private final TextView number, change;
    /** Is told when the difference comes or goes, as it takes some space in all rows */
    private final Runnable onSpaceChange;
    private final int wonColor, lostColor;
    /** The points of the player, and the ones that the row shows */
    private int points, shown;
    private boolean known, open;
    private ValueAnimator counting;
    private final Runnable count = this::count, close = this::close;

    VpChange(TextView number, TextView change, Runnable onSpaceChange) {
        this.number = number;
        this.change = change;
        this.onSpaceChange = onSpaceChange;
        int text = change.getCurrentTextColor(); // still the one of the theme
        boolean onDark = Color.red(text) + Color.green(text) + Color.blue(text) > 3 * 128;
        wonColor = ContextCompat.getColor(change.getContext(), onDark ? R.color.pointsWonOnDark : R.color.pointsWonOnLight);
        lostColor = ContextCompat.getColor(change.getContext(), onDark ? R.color.pointsLostOnDark : R.color.pointsLostOnLight);
    }

    /** @param animate false for the first points of a game, or if they aren't shown */
    void set(int newPoints, boolean animate) {
        if (known && newPoints == points)
            return;
        boolean first = !known;
        known = true;
        points = newPoints;
        if (first || !animate || !number.isShown() || !CardView.animationsOn(number.getContext())) {
            stop();
            show(points);
            return;
        }
        if (counting != null)
            return; // the rest follows when it has counted, see count()
        hold();
    }

    private void show(int newPoints) {
        shown = newPoints;
        number.setText(String.valueOf(newPoints).replace('-', '\u2212'));
        DeckView.setPileNumberSize(number, DeckView.COUNT_TEXT_DP);
    }

    /** @return whether the difference takes some space */
    boolean isOpen() {
        return open;
    }

    private void hold() {
        number.removeCallbacks(count);
        number.removeCallbacks(close);
        if (points == shown) { // won and lost again
            close();
            return;
        }
        showChange(points - shown);
        if (!open) {
            open = true;
            onSpaceChange.run();
            change.animate().cancel();
            change.setAlpha(0);
            change.animate().alpha(1).setDuration(GROW_MS).start();
        } else {
            onSpaceChange.run(); // it can be wider now
            change.animate().cancel();
            change.setAlpha(1);
        }
        number.postDelayed(count, HOLD_MS);
    }

    private void showChange(int difference) {
        if (difference == 0) { // counted down
            change.setAlpha(0);
            return;
        }
        change.setText((difference < 0 ? "\u2212" : "+") + Math.abs(difference));
        change.setTextColor(difference > 0 ? wonColor : lostColor);
        change.setTypeface(Fonts.getText(change.getContext(), true));
    }

    private void count() {
        final int from = shown, to = points;
        number.animate().cancel();
        number.animate().scaleX(BIG).scaleY(BIG).setDuration(GROW_MS).setInterpolator(new DecelerateInterpolator()).start();
        counting = ValueAnimator.ofFloat(0, 1).setDuration(COUNT_MS);
        counting.setStartDelay(GROW_MS);
        counting.setInterpolator(new AccelerateDecelerateInterpolator());
        counting.addUpdateListener(a -> {
            show(from + Math.round((to - from) * (float) a.getAnimatedValue()));
            showChange(to - shown);
        });
        counting.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (cancelled)
                    return;
                counting = null;
                show(to);
                number.animate().scaleX(1).scaleY(1).setDuration(SHRINK_MS).setInterpolator(new DecelerateInterpolator()).start();
                if (points != shown) {
                    hold();
                    return;
                }
                number.postDelayed(close, SHRINK_MS);
            }
        });
        counting.start();
    }

    private void close() {
        if (!open)
            return;
        open = false;
        onSpaceChange.run();
    }

    private void stop() {
        number.removeCallbacks(count);
        number.removeCallbacks(close);
        if (counting != null)
            counting.cancel();
        counting = null;
        number.animate().cancel();
        number.setScaleX(1);
        number.setScaleY(1);
        close();
    }
}
