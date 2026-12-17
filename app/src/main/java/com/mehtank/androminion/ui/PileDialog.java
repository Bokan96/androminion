package com.mehtank.androminion.ui;

import java.util.LinkedHashMap;
import java.util.Map;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.vdom.comms.MyCard;

/**
 * The cards of your deck or your discard pile over the darkened game, each card once with its number. A tap on a card
 * shows its details, a tap anywhere else closes the list.
 */
class PileDialog extends Dialog {
    /** On the darkened screen, the text is light in every theme, see CardPreview */
    private static final int LIGHT_TEXT = 0xFFF3EADB;
    private static final float DIM = 0.85f;
    private static final int MAX_WIDTH_DP = 560;

    private final Context context;
    private final String title;
    private final int[] cards;

    /**
     * @param context has the colours of the theme, unlike the dialog's own
     * @param cards the cards as the engine sends them, already sorted like the hand
     */
    PileDialog(Context context, String title, int[] cards) {
        super(context, R.style.CardPreview);
        this.context = context;
        this.title = title;
        this.cards = cards;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setDimAmount(DIM);

        LinearLayout page = new LinearLayout(context);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER);
        page.setPadding(dp(16), dp(24), dp(16), dp(24));
        page.setOnClickListener(v -> dismiss());

        TextView heading = new TextView(context);
        heading.setText(title);
        heading.setTextSize(20);
        heading.setTextColor(LIGHT_TEXT);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        heading.setGravity(Gravity.CENTER);
        page.addView(heading);

        // The same card is shown once, in the order the engine sent them
        Map<Integer, Integer> counts = new LinkedHashMap<Integer, Integer>();
        for (int card : cards) {
            Integer count = counts.get(card);
            counts.put(card, count == null ? 1 : count + 1);
        }

        int columns = context.getResources().getInteger(R.integer.columns_squares);
        DisplayMetrics screen = context.getResources().getDisplayMetrics();
        int width = Math.min(screen.widthPixels - page.getPaddingLeft() - page.getPaddingRight(), dp(MAX_WIDTH_DP));
        int gap = context.getResources().getDimensionPixelSize(R.dimen.margin_cards);
        int tileWidth = (width - (columns - 1) * gap) / columns;

        CardGroup group = new CardGroup(context, true)
                .setLayout(CardView.hasPictures(context) ? CardGroup.Layout.PICTURE : CardGroup.Layout.SQUARE);
        LinearLayout row = null;
        for (Map.Entry<Integer, Integer> entry : counts.entrySet()) {
            if (row == null || row.getChildCount() == columns) {
                row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_HORIZONTAL);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = page.getChildCount() == 1 ? dp(16) : gap;
                page.addView(row, lp);
            }
            MyCard card = GameTableViews.intToMyCard(entry.getKey());
            final CardView view = new CardView(context, group, card);
            view.getState().onTable = true; // shows the number like on a pile
            view.setCountLeft(entry.getValue());
            view.hideCost();
            view.setOnClickListener(v -> view.onLongClick(view)); // the details
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(tileWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = row.getChildCount() == 0 ? 0 : gap;
            row.addView(view, lp);
        }

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOnClickListener(v -> dismiss());
        scroll.addView(page, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private int dp(int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}
