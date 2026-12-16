package com.mehtank.androminion.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.widget.GridView;

/**
 * A grid of cards that is as high as its cards need. A plain GridView can't do that inside a ScrollView.
 */
public class BoardGridView extends GridView {
    /** The integer resource with the number of columns for this screen width, or 0 if the number is fixed. */
    private int columnsId;
    private final CardHold hold = new CardHold(this, (x, y) -> {
        int position = pointToPosition((int) x, (int) y);
        return position == INVALID_POSITION ? null : (CardView) getChildAt(position - getFirstVisiblePosition());
    });

    public BoardGridView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setVerticalScrollBarEnabled(false);

        TypedArray a = context.obtainStyledAttributes(attrs, new int[] { android.R.attr.numColumns });
        columnsId = a.getResourceId(0, 0);
        a.recycle();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        return hold.handle(event) || super.dispatchTouchEvent(event);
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
