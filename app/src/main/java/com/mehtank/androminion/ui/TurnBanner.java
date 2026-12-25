package com.mehtank.androminion.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;

import com.mehtank.androminion.R;

/** "Your turn", for about a second. It covers no card if the board has enough empty space, and lets taps through. */
public class TurnBanner extends TextView {
    private static final long IN_MS = 160, STAY_MS = 800, OUT_MS = 240;
    private static final float START_SCALE = 0.9f;

    private final Runnable leave = this::leave;

    public TurnBanner(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void show() {
        hide();
        setAlpha(0);
        setVisibility(VISIBLE);
        post(this::come); // after the layout, when the empty space of the new turn is known
    }

    void hide() {
        removeCallbacks(leave);
        animate().cancel();
        setVisibility(GONE);
    }

    private void come() {
        if (getVisibility() != VISIBLE)
            return;
        setTranslationY(getTopEdge());
        postDelayed(leave, IN_MS + STAY_MS);
        if (!CardView.animationsOn(getContext())) {
            setAlpha(1);
            return;
        }
        setScaleX(START_SCALE);
        setScaleY(START_SCALE);
        animate().alpha(1).scaleX(1).scaleY(1).setDuration(IN_MS).start();
    }

    private void leave() {
        if (CardView.animationsOn(getContext()))
            animate().alpha(0).setDuration(OUT_MS).withEndAction(this::hide).start();
        else
            hide();
    }

    /** @return where the banner is in the middle of the empty space between the piles and the cards in play */
    private int getTopEdge() {
        View frame = (View) getParent(), space = frame.findViewById(R.id.boardSpace);
        int[] frameAt = new int[2], spaceAt = new int[2];
        frame.getLocationInWindow(frameAt);
        space.getLocationInWindow(spaceAt);
        int top = Math.max(0, spaceAt[1] - frameAt[1]);
        int bottom = Math.min(frame.getHeight(), spaceAt[1] - frameAt[1] + space.getHeight());
        if (bottom - top < getHeight()) { // no room
            top = 0;
            bottom = frame.getHeight();
        }
        return (top + bottom - getHeight()) / 2;
    }
}
