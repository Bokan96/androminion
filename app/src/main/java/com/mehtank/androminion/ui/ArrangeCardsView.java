package com.mehtank.androminion.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import com.mehtank.androminion.R;
import com.mehtank.androminion.activities.GameActivity;
import com.vdom.comms.Event;
import com.vdom.comms.Event.EventObject;

/**
 * Lets the player decide which cards to discard, to trash and to put back on the deck, e.g. for Sentry.
 */
public class ArrangeCardsView extends BottomInputView {
    private static final String TAG = "ArrangeCardsView";

    /** @param cards indices into the cards in play */
    public ArrangeCardsView(GameActivity top, String header, int[] cards) {
        super(top, header); // calls makeContentView
        setClipChildren(false); // the cards can be dragged over the edge
        final ArrangeCardsArea area = (ArrangeCardsArea) findViewById(R.id.arrangeArea);
        for (int card : cards)
            area.addCard(GameTableViews.intToMyCard(card));
        findViewById(R.id.accept).setOnClickListener(v -> {
            ((ViewGroup) getParent()).removeView(this);
            top.handle(new Event(Event.EType.CARDARRANGEMENT).setObject(new EventObject(area.getArrangement())));
        });
    }

    @Override
    protected View makeContentView(GameActivity activity) {
        return LayoutInflater.from(activity).inflate(R.layout.view_arrangecards, this, false);
    }
}
