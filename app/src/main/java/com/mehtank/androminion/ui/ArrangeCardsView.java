package com.mehtank.androminion.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.activities.GameActivity;
import com.vdom.api.Card;
import com.vdom.core.Cards;
import com.vdom.comms.Event;
import com.vdom.comms.Event.EventObject;

/**
 * Lets the player decide which cards to discard, to trash and to put back on the deck: for Sentry, Lookout and
 * Cartographer. Cartographer can't trash, and Lookout trashes exactly one card and discards exactly one. For Golem, the
 * player puts the two Actions it found into the order in which they are played.
 */
public class ArrangeCardsView extends BottomInputView {
    private static final String TAG = "ArrangeCardsView";

    /**
     * @param card the card that looks at the cards
     * @param cards indices into the cards in play
     * @param highlighted whether the card can be seen on the table: then its name isn't there, only what to do
     */
    public ArrangeCardsView(GameActivity top, Card card, int[] cards, boolean highlighted) {
        super(top, Strings.getCardName(card)); // calls makeContentView
        setClipChildren(false); // the cards can be dragged over the edge
        final ArrangeCardsArea area = (ArrangeCardsArea) findViewById(R.id.arrangeArea);
        final View accept = findViewById(R.id.accept);
        TextView summary = (TextView) findViewById(R.id.arrangeSummary);
        if (card.equals(Cards.lookout)) {
            summary.setText(R.string.arrange_lookout_summary);
            area.setLimits(1, Math.min(1, cards.length - 1));
        } else if (card.equals(Cards.cartographer)) {
            summary.setText(R.string.arrange_cartographer_summary);
            area.setWithoutTrash();
        } else if (card.equals(Cards.golem)) {
            summary.setText(R.string.arrange_golem_summary);
            area.setPlayOrder();
        }
        if (highlighted) {
            ((TextView) findViewById(R.id.title)).setText(summary.getText());
            summary.setVisibility(GONE);
        }
        for (int c : cards)
            area.addCard(GameTableViews.intToMyCard(c));
        area.setOnChangeListener(() -> accept.setEnabled(area.isComplete()));
        accept.setEnabled(area.isComplete());
        accept.setOnClickListener(v -> {
            ((ViewGroup) getParent()).removeView(this);
            top.handle(new Event(Event.EType.CARDARRANGEMENT).setObject(new EventObject(area.getArrangement())));
        });
    }

    @Override
    protected View makeContentView(GameActivity activity) {
        return LayoutInflater.from(activity).inflate(R.layout.view_arrangecards, this, false);
    }
}
