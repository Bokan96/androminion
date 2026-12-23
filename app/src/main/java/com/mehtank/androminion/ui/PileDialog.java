package com.mehtank.androminion.ui;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.vdom.comms.MyCard;

/**
 * Cards over the darkened game, each card once with its number, in one or more sections such as your deck and your
 * discard pile. Optionally a button switches to another list, such as all your cards. A tap on a card shows its
 * details, a tap anywhere else closes the list.
 */
class PileDialog extends Dialog {
    /** On the darkened screen, the text is light in every theme, see CardPreview */
    private static final int LIGHT_TEXT = 0xFFF3EADB;
    private static final float DIM = 0.85f;
    private static final int MAX_WIDTH_DP = 560;

    /** A heading and its cards, as the engine sends them, already sorted like the hand */
    static class Section {
        final String title;
        final int[] cards;

        Section(String title, int[] cards) {
            this.title = title;
            this.cards = cards;
        }
    }

    private final Context context;
    private List<Section> shown, other;
    private String switchText, otherSwitchText;
    private LinearLayout content;
    private Button switchButton;

    /** @param context has the colours of the theme, unlike the dialog's own */
    PileDialog(Context context, String title, int[] cards) {
        this(context, Collections.singletonList(new Section(title, cards)), null, null, null);
    }

    /**
     * @param switchText the button that shows the other list, or null for no button
     * @param otherSwitchText the button that shows the first list again
     */
    PileDialog(Context context, List<Section> sections, String switchText, List<Section> other, String otherSwitchText) {
        super(context, R.style.CardPreview);
        this.context = context;
        this.shown = sections;
        this.other = other;
        this.switchText = switchText;
        this.otherSwitchText = otherSwitchText;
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

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        page.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (other != null && switchText != null) {
            switchButton = new Button(context, null, 0, R.style.Widget_Tabletop_Button); // like the app's other buttons
            switchButton.setOnClickListener(v -> switchLists());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(24);
            page.addView(switchButton, lp);
        }
        show(shown, switchText);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOnClickListener(v -> dismiss());
        scroll.addView(page, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** The other list instead of this one, e.g. all your cards instead of your deck and discard pile */
    private void switchLists() {
        List<Section> sections = other;
        other = shown;
        shown = sections;
        String text = otherSwitchText;
        otherSwitchText = switchText;
        switchText = text;
        show(shown, switchText);
    }

    private void show(List<Section> sections, String buttonText) {
        content.removeAllViews();
        for (Section section : sections)
            addSection(section);
        if (switchButton != null)
            switchButton.setText(buttonText);
    }

    private void addSection(Section section) {
        TextView heading = new TextView(context);
        heading.setText(section.title);
        heading.setTextSize(20);
        heading.setTextColor(LIGHT_TEXT);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        heading.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headingParams.topMargin = content.getChildCount() == 0 ? 0 : dp(28);
        content.addView(heading, headingParams);

        // The same card is shown once, in the order the engine sent them
        Map<Integer, Integer> counts = new LinkedHashMap<Integer, Integer>();
        for (int card : section.cards) {
            Integer count = counts.get(card);
            counts.put(card, count == null ? 1 : count + 1);
        }

        int columns = context.getResources().getInteger(R.integer.columns_squares);
        DisplayMetrics screen = context.getResources().getDisplayMetrics();
        int width = Math.min(screen.widthPixels - dp(32), dp(MAX_WIDTH_DP));
        int gap = context.getResources().getDimensionPixelSize(R.dimen.margin_cards);
        int tileWidth = (width - (columns - 1) * gap) / columns;

        CardGroup group = new CardGroup(context, true).setLayout(CardView.getSmallPileLayout(context, false));
        if (counts.isEmpty()) {
            addEmptyRow(group, width, tileWidth); // e.g. an empty discard pile: its place stays
            return;
        }
        LinearLayout row = null;
        boolean first = true;
        for (Map.Entry<Integer, Integer> entry : counts.entrySet()) {
            if (row == null || row.getChildCount() == columns) {
                row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_HORIZONTAL);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = first ? dp(16) : gap;
                first = false;
                content.addView(row, lp);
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
    }

    /** A row as high as one of cards, without cards: an invisible card of the other lists keeps the height */
    private void addEmptyRow(CardGroup group, int width, int tileWidth) {
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(16);
        int sample = sampleCard();
        if (sample < 0) {
            rowParams.height = dp(96);
            content.addView(new LinearLayout(context), rowParams);
            return;
        }
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_HORIZONTAL);
        CardView view = new CardView(context, group, GameTableViews.intToMyCard(sample));
        view.getState().onTable = true;
        view.hideCost();
        view.setVisibility(View.INVISIBLE);
        row.addView(view, new LinearLayout.LayoutParams(tileWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(row, rowParams);
    }

    /** @return a card of any of the lists, or -1 */
    private int sampleCard() {
        for (List<Section> sections : java.util.Arrays.asList(shown, other)) {
            if (sections == null)
                continue;
            for (Section section : sections) {
                if (section.cards.length > 0)
                    return section.cards[0];
            }
        }
        return -1;
    }

    private int dp(int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}
