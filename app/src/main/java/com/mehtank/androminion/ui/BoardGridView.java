package com.mehtank.androminion.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.GridView;

/**
 * A grid of cards that is as high as its cards need. A plain GridView can't do that inside a ScrollView.
 */
public class BoardGridView extends GridView {
    /** The integer resource with the number of columns for this screen width, or 0 if the number is fixed. */
    private int columnsId;
    /** The card under the finger while this can be a tap, see tap() */
    private int tapped = INVALID_POSITION;
    private float downX, downY;
    private final int touchSlop;
    private final CardHold hold = new CardHold(this, (x, y) -> {
        int position = pointToPosition((int) x, (int) y);
        return position == INVALID_POSITION ? null : (CardView) getChildAt(position - getFirstVisiblePosition());
    });

    public BoardGridView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setVerticalScrollBarEnabled(false);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();

        TypedArray a = context.obtainStyledAttributes(attrs, new int[] { android.R.attr.numColumns });
        columnsId = a.getResourceId(0, 0);
        a.recycle();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        return hold.handle(event) || tap(event) || super.dispatchTouchEvent(event);
    }

    /**
     * A tap counts as soon as the finger is lifted. Android's grids wait for 64 ms, and so did the sound of the card.
     *
     * @return true if the event was the end of a tap
     */
    private boolean tap(MotionEvent event) {
        int position = tapped;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                tapped = pointToPosition((int) downX, (int) downY);
                return false;
            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(event.getX() - downX, event.getY() - downY) > touchSlop)
                    tapped = INVALID_POSITION;
                return false;
            case MotionEvent.ACTION_UP:
                break;
            default: // something else gets the touch, such as the page that scrolls
                tapped = INVALID_POSITION;
                return false;
        }
        tapped = INVALID_POSITION;
        View card = position == INVALID_POSITION ? null : getChildAt(position - getFirstVisiblePosition());
        if (card == null || !isEnabled() || position >= getCount() || !getAdapter().isEnabled(position)
                || pointToPosition((int) event.getX(), (int) event.getY()) != position)
            return false;
        MotionEvent cancel = MotionEvent.obtain(event);
        cancel.setAction(MotionEvent.ACTION_CANCEL); // for the grid, or it would count a second time
        super.dispatchTouchEvent(cancel);
        cancel.recycle();
        performItemClick(card, position, getItemIdAtPosition(position));
        return true;
    }

    /** @param columnsId the integer resource with the number of columns */
    public void setColumns(int columnsId) {
        this.columnsId = columnsId;
        resetColumns();
    }

    public void resetColumns() {
        if (columnsId != 0)
            setNumColumns(getResources().getInteger(columnsId));
    }

    /** Creates all tiles again, because they look different now. */
    public void recreateTiles() {
        setAdapter(getAdapter());
    }

    /** The game isn't restarted when a tablet is rotated or a foldable is opened, so update the tiles here. */
    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        resetColumns();
        recreateTiles(); // in case the size of text and dp has changed
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(Integer.MAX_VALUE >> 2, MeasureSpec.AT_MOST));
    }
}
