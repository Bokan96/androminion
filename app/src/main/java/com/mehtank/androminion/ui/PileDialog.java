package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.vdom.comms.MyCard;

/**
 * Cards over the darkened game, each card once with its number, in one or more sections such as a player's cards or
 * the trash. Your own cards open all together under a framed title; a tap on it splits them into your deck, your
 * discard pile and your hand, and another tap puts them together again, each time with the cards sliding to their
 * place. A tap on a card shows its details, a tap anywhere else closes the list.
 */
class PileDialog extends Dialog {
    /** On the darkened screen, the text is light in every theme, see CardPreview */
    private static final int LIGHT_TEXT = 0xFFF3EADB;
    private static final float DIM = 0.85f;
    private static final int MAX_WIDTH_DP = 560;
    private static final long SLIDE_MS = 320;
    /** Where the framed title is: below the status bar and the game's top bar */
    private static final int TOP_DP = 96;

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
    /** Shown as they are, or the parts that the framed title splits the cards into */
    private final List<Section> sections;
    /** The framed title of all the cards, or null: then the sections are simply shown */
    private final String allTitle;
    private final int[] all;
    private boolean split;
    private LinearLayout content;
    /** The cards' tiles and the headings now shown, to slide them when the view changes */
    private final List<CardView> tiles = new ArrayList<CardView>();
    private final List<View> headings = new ArrayList<View>();

    /** @param context has the colours of the theme, unlike the dialog's own */
    PileDialog(Context context, String title, int[] cards) {
        this(context, Collections.singletonList(new Section(title, cards)), null, null);
    }

    PileDialog(Context context, List<Section> sections) {
        this(context, sections, null, null);
    }

    /**
     * All the cards under a framed title, which splits them into these parts; empty parts are left out
     * @param allTitle e.g. "All cards (10)"
     */
    static PileDialog splittable(Context context, String allTitle, int[] all, List<Section> parts) {
        return new PileDialog(context, parts, allTitle, all);
    }

    private PileDialog(Context context, List<Section> sections, String allTitle, int[] all) {
        super(context, R.style.CardPreview);
        this.context = context;
        this.sections = sections;
        this.allTitle = allTitle;
        this.all = all;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setDimAmount(DIM);

        LinearLayout page = new LinearLayout(context);
        page.setOrientation(LinearLayout.VERTICAL);
        // A framed title stays where it is when the cards split below it, so the list starts at the same height,
        // below the status bar and the game's top bar; a list without one is centred
        page.setGravity(allTitle != null ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER);
        page.setPadding(dp(16), allTitle != null ? dp(TOP_DP) : dp(24), dp(16), dp(24));
        page.setOnClickListener(v -> dismiss());

        if (allTitle != null) {
            // In the same place in both views, so that it can be tapped again without looking for it
            Button title = new Button(context, null, 0, R.style.Widget_Tabletop_Button);
            title.setText(allTitle);
            title.setTextSize(18);
            title.setOnClickListener(v -> toggle());
            page.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        page.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        show(false);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOnClickListener(v -> dismiss());
        scroll.addView(page, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** All the cards together, or split into deck, discard pile and hand */
    private void toggle() {
        split = !split;
        show(animationsOn());
    }

    /** @param slide whether the cards slide from where the same cards were in the last view */
    private void show(boolean slide) {
        Map<Integer, int[]> before = slide ? positions() : null;
        content.removeAllViews();
        tiles.clear();
        headings.clear();
        if (allTitle == null) {
            for (Section section : sections)
                addSection(section.title, section.cards);
        } else if (!split) {
            addSection(null, all);
        } else {
            for (Section section : sections) {
                if (section.cards.length > 0)
                    addSection(section.title, section.cards);
            }
        }
        if (before != null)
            content.post(() -> slideFrom(before));
    }

    /** @return where each card's tile is on the screen; a card in several parts, the first */
    private Map<Integer, int[]> positions() {
        Map<Integer, int[]> places = new HashMap<Integer, int[]>();
        for (CardView tile : tiles) {
            int card = tile.getState().c.id;
            if (!places.containsKey(card)) {
                int[] place = new int[2];
                tile.getLocationOnScreen(place);
                places.put(card, place);
            }
        }
        return places;
    }

    /** Every tile slides from where its card was to its new place; the headings come in slowly */
    private void slideFrom(Map<Integer, int[]> before) {
        DecelerateInterpolator ease = new DecelerateInterpolator();
        for (CardView tile : tiles) {
            int[] from = before.get(tile.getState().c.id);
            if (from == null) {
                tile.setAlpha(0);
                tile.animate().alpha(1).setDuration(SLIDE_MS).start();
                continue;
            }
            int[] now = new int[2];
            tile.getLocationOnScreen(now);
            tile.setTranslationX(from[0] - now[0]);
            tile.setTranslationY(from[1] - now[1]);
            tile.animate().translationX(0).translationY(0).setDuration(SLIDE_MS).setInterpolator(ease).start();
        }
        for (View heading : headings) {
            heading.setAlpha(0);
            heading.animate().alpha(1).setDuration(SLIDE_MS).start();
        }
    }

    /** @param title the section's heading, or null for none */
    private void addSection(String title, int[] cards) {
        if (title != null) {
            TextView heading = new TextView(context);
            heading.setText(title);
            heading.setTextSize(20);
            heading.setTextColor(LIGHT_TEXT);
            heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            heading.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            headingParams.topMargin = content.getChildCount() == 0 && allTitle == null ? 0 : dp(24);
            content.addView(heading, headingParams);
            headings.add(heading);
        }

        // The same card is shown once, in the order the engine sent them
        Map<Integer, Integer> counts = new LinkedHashMap<Integer, Integer>();
        for (int card : cards) {
            Integer count = counts.get(card);
            counts.put(card, count == null ? 1 : count + 1);
        }

        int columns = context.getResources().getInteger(R.integer.columns_squares);
        DisplayMetrics screen = context.getResources().getDisplayMetrics();
        int width = Math.min(screen.widthPixels - dp(32), dp(MAX_WIDTH_DP));
        int gap = context.getResources().getDimensionPixelSize(R.dimen.margin_cards);
        int tileWidth = (width - (columns - 1) * gap) / columns;

        CardGroup group = new CardGroup(context, true).setLayout(CardView.getSmallPileLayout(context, false));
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
            tiles.add(view);
        }
    }

    private boolean animationsOn() {
        return Settings.Global.getFloat(context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1) > 0;
    }

    private int dp(int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}
