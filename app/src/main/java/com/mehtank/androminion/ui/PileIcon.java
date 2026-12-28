package com.mehtank.androminion.ui;

import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * Your deck or the trash in the top bar. When a card is on its way there, the icon first grows and comes a little
 * towards the table, then it takes the card with a nod, and after the last card it goes back to its place. So one sees
 * where the card goes before it is gone. Nothing moves when the system turns animations off.
 */
class PileIcon {
    /** How long before the first card the icon opens, and how long after one card the next one follows */
    private static final long LEAD_MS = 160, APART_MS = 80;
    private static final float OPEN_SCALE = 1.35f, NOD_SCALE = 1.55f, POP_SCALE = 1.22f;
    private static final int OPEN_DP = 6;
    private static final long OPEN_MS = 180, NOD_MS = 80, STAY_MS = 220, SETTLE_MS = 280, POP_UP_MS = 120, POP_DOWN_MS = 200;

    private final View view;
    /** How many cards are on their way */
    private int coming;
    /** When the last one of them starts */
    private long nextCard;
    private boolean open;
    private final Runnable settle = this::settle;

    PileIcon(View view) {
        this.view = view;
    }

    View getView() {
        return view;
    }

    /**
     * A card is about to glide to the icon; arrive() follows
     * @return how long it has to wait, for the icon and for the cards before it
     */
    long expect() {
        long now = SystemClock.uptimeMillis();
        nextCard = open ? Math.max(now, nextCard + APART_MS) : now + LEAD_MS;
        coming++;
        open();
        return nextCard - now;
    }

    /** The card is there */
    void arrive() {
        coming = Math.max(0, coming - 1);
        if (!open)
            return;
        view.animate().cancel();
        view.animate().scaleX(NOD_SCALE).scaleY(NOD_SCALE).translationY(getOpenOffset()).setDuration(NOD_MS).setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> view.animate().scaleX(OPEN_SCALE).scaleY(OPEN_SCALE).setDuration(NOD_MS).start()).start();
        if (coming == 0)
            settleAfter(STAY_MS);
    }

    /** A card has come or gone without gliding */
    void bump() {
        open();
        if (coming == 0)
            settleAfter(OPEN_MS + STAY_MS);
    }

    /** A short, smaller pop: only the number has changed, e.g. because you have drawn cards */
    void pop() {
        if (!open)
            pop(view, POP_SCALE);
    }

    /** A short pop of an icon in the top bar. Not when the system turns animations off. */
    static void pop(View view, float scale) {
        if (!CardView.animationsOn(view.getContext()) || !view.isShown())
            return;
        view.animate().cancel();
        view.animate().scaleX(scale).scaleY(scale).setDuration(POP_UP_MS).setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> view.animate().scaleX(1).scaleY(1).setDuration(POP_DOWN_MS).start()).start();
    }

    private void open() {
        view.removeCallbacks(settle);
        if (open || !CardView.animationsOn(view.getContext()) || !view.isShown())
            return;
        open = true;
        // It may stick out of the top bar
        for (ViewParent bar = view.getParent(); bar instanceof ViewGroup && ((ViewGroup) bar).getHeight() < 3 * view.getHeight(); bar = bar.getParent())
            ((ViewGroup) bar).setClipChildren(false);
        view.animate().cancel();
        view.animate().scaleX(OPEN_SCALE).scaleY(OPEN_SCALE).translationY(getOpenOffset()).setDuration(OPEN_MS)
                .setInterpolator(new OvershootInterpolator()).start();
    }

    private float getOpenOffset() {
        return OPEN_DP * view.getResources().getDisplayMetrics().density;
    }

    private void settleAfter(long millis) {
        view.removeCallbacks(settle);
        view.postDelayed(settle, millis);
    }

    private void settle() {
        open = false;
        view.animate().cancel();
        view.animate().scaleX(1).scaleY(1).translationY(0).setDuration(SETTLE_MS).setInterpolator(new DecelerateInterpolator()).start();
    }

    /** Back in its place at once: another game starts, or the game is over */
    void reset() {
        coming = 0;
        open = false;
        view.removeCallbacks(settle);
        view.animate().cancel();
        view.setScaleX(1);
        view.setScaleY(1);
        view.setTranslationY(0);
    }
}
