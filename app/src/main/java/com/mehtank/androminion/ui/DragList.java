package com.mehtank.androminion.ui;

import android.animation.LayoutTransition;
import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;

/**
 * A vertical list whose rows can be dragged to another place. The row follows the finger, and the others move aside.
 * What starts it is up to the owner of the list, see drag(), e.g. holding a row.
 */
public class DragList extends LinearLayout {
    public interface OnMoveListener {
        /** @param from the old place among the children of the list */
        void onMove(int from, int to);
    }

    private static final int MOVE_MS = 160;
    private static final float LIFTED_SCALE = 1.03f;

    private View dragged;
    private int first, last, from, to;
    private float touchY, startY;
    private OnMoveListener listener;

    public DragList(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    /**
     * From now on, until the finger is lifted, this row follows it.
     * @param first the first child that can change its place
     * @param last the last one
     */
    public void drag(View row, int first, int last, OnMoveListener listener) {
        int place = indexOfChild(row);
        if (dragged != null || place < first || place > last)
            return;
        dragged = row;
        this.first = first;
        this.last = last;
        this.listener = listener;
        from = to = place;
        startY = touchY;
        getParent().requestDisallowInterceptTouchEvent(true); // the page would scroll
        row.clearFocus();
        row.setTranslationZ(8 * getResources().getDisplayMetrics().density);
        row.animate().scaleX(LIFTED_SCALE).scaleY(LIFTED_SCALE).setDuration(MOVE_MS / 2).start();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        touchY = event.getY();
        boolean handled = super.dispatchTouchEvent(event);
        if (dragged == null)
            return handled;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_MOVE)
            move();
        else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)
            drop();
        return true;
    }

    /** What was touched first, e.g. the row, doesn't get the rest of the movement */
    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return dragged != null || super.onInterceptTouchEvent(event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        return dragged != null || super.onTouchEvent(event);
    }

    private void move() {
        float shift = Math.max(getChildAt(first).getTop() - dragged.getTop(),
                Math.min(getChildAt(last).getBottom() - dragged.getBottom(), touchY - startY));
        dragged.setTranslationY(shift);
        // It takes the place of the rows whose middle it has passed
        int place = from;
        for (int i = first; i <= last; i++) {
            float middle = (getChildAt(i).getTop() + getChildAt(i).getBottom()) / 2f;
            if (i < from && dragged.getTop() + shift < middle)
                place = Math.min(place, i);
            else if (i > from && dragged.getBottom() + shift > middle)
                place = Math.max(place, i);
        }
        if (place == to)
            return;
        to = place;
        for (int i = first; i <= last; i++) {
            if (i != from)
                getChildAt(i).animate().translationY(getAside(i)).setDuration(MOVE_MS).start();
        }
    }

    /** @return how far a row moves aside for the dragged one */
    private int getAside(int place) {
        return place > from && place <= to ? -getSpace(dragged) : place < from && place >= to ? getSpace(dragged) : 0;
    }

    private static int getSpace(View row) {
        LayoutParams lp = (LayoutParams) row.getLayoutParams();
        return row.getHeight() + lp.topMargin + lp.bottomMargin;
    }

    /** The rows get their new places, and glide the rest of the way there */
    private void drop() {
        View row = dragged;
        int moved = 0;
        for (int i = Math.min(from, to); i <= Math.max(from, to); i++)
            moved += i == from ? 0 : i > from ? getSpace(getChildAt(i)) : -getSpace(getChildAt(i));
        for (int i = first; i <= last; i++) {
            View other = getChildAt(i);
            other.animate().cancel();
            other.setTranslationY(other.getTranslationY() - (other == row ? moved : getAside(i)));
        }
        dragged = null;
        if (to != from) {
            LayoutTransition transition = getLayoutTransition();
            setLayoutTransition(null); // the rows already are where they belong
            removeViewAt(from);
            addView(row, to);
            setLayoutTransition(transition);
        }
        for (int i = first; i <= last; i++)
            getChildAt(i).animate().translationY(0).scaleX(1).scaleY(1).setDuration(MOVE_MS).start();
        row.setTranslationZ(0);
        if (to != from)
            listener.onMove(from, to);
    }
}
