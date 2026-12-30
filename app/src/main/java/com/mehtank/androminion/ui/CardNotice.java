package com.mehtank.androminion.ui;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import android.content.Context;
import android.util.AttributeSet;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.RemotePlayer;

/**
 * Shows for a few seconds which cards the players have discarded or trashed, with one row for each. A tap closes it.
 */
public class CardNotice extends LinearLayout {
    private static final int SHOW_MILLIS = 4000;
    private static final int FADE_MILLIS = 200;
    private static final int MAX_WIDTH_DP = 440;
    /** The engine reports every card on its own. Cards with less time between them are shown together. */
    private static final int TOGETHER_MILLIS = 1500;

    private class Row {
        final LinearLayout view;
        final CardGroup cards;
        long lastCard;

        Row(String text) {
            Context context = getContext();
            view = new LinearLayout(context);
            view.setOrientation(VERTICAL);

            TextView title = new TextView(context);
            title.setTextAppearance(context, R.style.style_cardview_name);
            title.setText(playerNames.colorOnPanel(text));
            float density = getResources().getDisplayMetrics().density;
            title.setPadding(0, Math.round(6 * density), 0, Math.round(5 * density));
            view.addView(title);

            // With their pictures in the Images style, like the cards in the hand
            cards = new CardGroup(context, false).setLayout(CardView.hasPictures(context) ? CardGroup.Layout.HAND_PICTURE : CardGroup.Layout.MAT);
            CardRowView row = new CardRowView(context, null);
            row.setCards(cards, (card, group, position) -> clear());
            view.addView(row, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private final Map<String, Row> rows = new HashMap<String, Row>();
    private PlayerNames playerNames;
    private boolean fadingOut;
    private final Runnable fadeOut = () -> {
        fadingOut = true;
        animate().alpha(0).setDuration(FADE_MILLIS).withEndAction(this::clear);
    };

    public CardNotice(Context context, AttributeSet attrs) {
        super(context, attrs);
        SoundEffects.setGoesBack(this, true);
        SoundEffects.setOnClickListener(this, v -> clear());
    }

    public void setPlayerNames(PlayerNames playerNames) {
        this.playerNames = playerNames;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = Math.min(MeasureSpec.getSize(widthMeasureSpec), Math.round(MAX_WIDTH_DP * getResources().getDisplayMetrics().density));
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightMeasureSpec);
    }

    public void showDiscarded(String player, Card card) {
        MyCard c = RemotePlayer.makeMyCard(card, Integer.MAX_VALUE, false, false, false, false, true);
        Strings.localizeMyCard(c);
        show(Strings.format(R.string.discard_notice, player), c);
    }

    public void showTrashed(String player, MyCard card) {
        show(Strings.format(R.string.trash_notice, player), card);
    }

    private void show(String title, MyCard card) {
        long now = System.currentTimeMillis();
        for (Iterator<Row> i = rows.values().iterator(); i.hasNext();) {
            Row old = i.next();
            if (now - old.lastCard > SHOW_MILLIS) { // it was only kept because of another row
                removeView(old.view);
                i.remove();
            }
        }
        Row row = rows.get(title);
        if (row == null) {
            row = new Row(title);
            rows.put(title, row);
            addView(row.view);
        } else if (now - row.lastCard > TOGETHER_MILLIS) {
            row.cards.clear();
        }
        row.lastCard = now;

        row.cards.addCard(card);

        removeCallbacks(fadeOut);
        postDelayed(fadeOut, SHOW_MILLIS);
        if (getVisibility() == VISIBLE && !fadingOut)
            return;
        animate().cancel();
        if (!fadingOut)
            setAlpha(0);
        fadingOut = false;
        setVisibility(VISIBLE);
        animate().alpha(1).setDuration(FADE_MILLIS).withEndAction(null);
    }

    public void clear() {
        animate().cancel();
        fadingOut = false;
        removeCallbacks(fadeOut);
        rows.clear();
        removeAllViews();
        setVisibility(GONE);
    }
}
