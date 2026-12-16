package com.mehtank.androminion.ui;

import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * Shows the details of a card when the player holds it. Android's own long press takes about twice as long, and can't be
 * changed for a single app. A group of cards passes all of its touch events to handle() first.
 */
class CardHold {
    static final int MILLIS = 250;

    /** A view with cards */
    interface Cards {
        /** @return the card at this position of the view, or null */
        CardView getCardAt(float x, float y);
    }

    private final View view;
    private final Cards cards;
    private final int touchSlop;
    private final Runnable show = this::show;

    private CardView card;
    private float downX, downY;
    private boolean shown, cancelling;

    CardHold(View view, Cards cards) {
        this.view = view;
        this.cards = cards;
        this.touchSlop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
    }

    /** @return true if the view must ignore this event, because it belongs to a card that has been shown */
    boolean handle(MotionEvent event) {
        if (cancelling)
            return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                stop();
                shown = false;
                downX = event.getX();
                downY = event.getY();
                card = cards.getCardAt(downX, downY);
                if (card != null)
                    view.postDelayed(show, MILLIS);
                break;
            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(event.getX() - downX, event.getY() - downY) > touchSlop)
                    stop();
                break;
            default: // the finger is gone, or there is a second one
                stop();
                break;
        }
        return shown;
    }

    private void stop() {
        view.removeCallbacks(show);
        card = null;
    }

    private void show() {
        CardView held = card;
        card = null;
        if (held == null || !held.isAttachedToWindow())
            return;
        showDetails(held);
        shown = true;

        // Without this, the card would also be selected when the finger is lifted
        long now = SystemClock.uptimeMillis();
        MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, downX, downY, 0);
        cancelling = true;
        view.dispatchTouchEvent(cancel);
        cancelling = false;
        cancel.recycle();
        view.getParent().requestDisallowInterceptTouchEvent(true); // and nothing scrolls behind it
    }

    static void showDetails(CardView card) {
        card.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        card.onLongClick(card);
    }
}
