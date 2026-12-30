package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewGroupOverlay;
import android.view.ViewTreeObserver;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.FullScreen;
import com.mehtank.androminion.util.SoundEffects;

/**
 * Cards over the darkened game, each card once with its number, in one or more sections such as a player's cards or
 * the trash. Your own cards open all together under a framed title; a tap on it splits them into your deck, your
 * discard pile, your hand and your Island mat, and another tap puts them together again. Each time every card moves
 * between its place among all the cards and its place in the parts, and its number counts on the way, see moveFrom().
 * A tap on a card shows its details, a tap anywhere else closes the list.
 */
class PileDialog extends Dialog {
    /** On the darkened screen, the text is light in every theme, see CardPreview */
    private static final int LIGHT_TEXT = 0xFFF3EADB;
    private static final float DIM = 0.85f;
    private static final int MAX_WIDTH_DP = 560;
    private static final long MOVE_MS = 260;
    /** Cards that join others stay until they have arrived, then they fade quickly */
    private static final long FADE_MS = 60;
    /** Fast at first, slow at the end, as Material moves things */
    private static final Interpolator EASE = new PathInterpolator(0.4f, 0f, 0.2f, 1f);
    /** The framed title is this far below the game's top bar */
    private static final int TOP_DP = 10;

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
    private final int topBarBottom;
    private boolean split;
    private LinearLayout page, content;
    /** The cards' tiles and the headings now shown, to slide them when the view changes */
    private final List<CardView> tiles = new ArrayList<CardView>();
    private final List<View> headings = new ArrayList<View>();
    /** Counts the numbers of the cards that move */
    private ValueAnimator counting;

    /** @param context has the colours of the theme, unlike the dialog's own */
    PileDialog(Context context, String title, int[] cards) {
        this(context, Collections.singletonList(new Section(title, cards)));
    }

    PileDialog(Context context, List<Section> sections) {
        this(context, sections, null, null, 0);
    }

    /**
     * All the cards under a framed title, which splits them into these parts; empty parts are left out
     * @param allTitle e.g. "All cards (10)"
     * @param topBarBottom see GameTable.getTopBarBottom()
     */
    static PileDialog splittable(Context context, String allTitle, int[] all, List<Section> parts, int topBarBottom) {
        return new PileDialog(context, parts, allTitle, all, topBarBottom);
    }

    private PileDialog(Context context, List<Section> sections, String allTitle, int[] all, int topBarBottom) {
        super(context, R.style.CardPreview);
        this.context = context;
        this.sections = sections;
        this.allTitle = allTitle;
        this.all = all;
        this.topBarBottom = topBarBottom;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SoundEffects.play(context, SoundEffects.Sound.OPEN);
        setOnCancelListener(dialog -> SoundEffects.cardsClosed(context));
        FullScreen.hideOverTable(this, context);
        getWindow().setDimAmount(DIM);

        page = new LinearLayout(context);
        page.setOrientation(LinearLayout.VERTICAL);
        // A framed title stays where it is when the cards split below it, so the list starts at the same height,
        // below the game's top bar; a list without one is centred
        page.setGravity(allTitle != null ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER);
        page.setPadding(dp(16), allTitle != null ? topBarBottom + dp(TOP_DP) : dp(24), dp(16), dp(24));
        page.setOnClickListener(v -> cancel());
        SoundEffects.noPhoneSound(page);
        // Cards move between the rows and the parts, so nothing may cut them off on the way
        page.setClipChildren(false);
        page.setClipToPadding(false);

        if (allTitle != null) {
            // In the same place in both views, so that it can be tapped again without looking for it
            Button title = new Button(context, null, 0, R.style.Widget_Tabletop_Button);
            title.setText(allTitle);
            title.setTextSize(18);
            SoundEffects.setOnClickListener(title, v -> toggle());
            page.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setClipChildren(false);
        page.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        show(false);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOnClickListener(v -> cancel());
        SoundEffects.noPhoneSound(scroll);
        scroll.addView(page, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** All the cards together, or split into deck, discard pile and hand */
    private void toggle() {
        split = !split;
        show(animationsOn());
    }

    /** @param move whether the cards move from where the same cards were in the last view, see moveFrom() */
    private void show(boolean move) {
        // What is shown now, and where on the screen, also while it is still moving
        Map<View, int[]> before = new HashMap<View, int[]>();
        List<CardView> oldTiles = new ArrayList<CardView>(tiles);
        List<View> oldHeadings = new ArrayList<View>(headings);
        if (counting != null)
            counting.cancel();
        page.getOverlay().clear();
        for (CardView tile : oldTiles)
            before.put(tile, placeOf(tile));
        for (View heading : oldHeadings)
            before.put(heading, placeOf(heading));
        for (View view : before.keySet())
            view.animate().cancel();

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
        if (!move || before.isEmpty())
            return;
        // After the new layout, before it is drawn, so that no card shows at its new place first
        content.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                content.getViewTreeObserver().removeOnPreDrawListener(this);
                moveFrom(oldTiles, oldHeadings, before);
                return true;
            }
        });
    }

    private static int[] placeOf(View view) {
        int[] place = new int[2];
        view.getLocationOnScreen(place);
        return place;
    }

    /**
     * Every card moves between the two views. Splitting, each card's tiles in the parts come out of its tile among all
     * the cards; putting them together, the tile among all the cards comes from the first of them, and the others
     * move onto it and fade there. Headings fade out and in. A card that wasn't there before grows in its place.
     * On the way, each number counts from what it was to what the card's tile has at the end, also on the cards that
     * fade there, so that no number jumps.
     */
    private void moveFrom(List<CardView> oldTiles, List<View> oldHeadings, Map<View, int[]> before) {
        Map<Integer, List<CardView>> oldByCard = byCard(oldTiles), newByCard = byCard(tiles);
        Map<CardView, int[]> numbers = new HashMap<CardView, int[]>(); // from, to
        for (Map.Entry<Integer, List<CardView>> entry : newByCard.entrySet()) {
            List<CardView> olds = oldByCard.get(entry.getKey());
            List<CardView> news = entry.getValue();
            for (int i = 0; i < news.size(); i++) {
                CardView tile = news.get(i);
                if (olds == null) {
                    tile.setAlpha(0);
                    tile.setScaleX(0.85f);
                    tile.setScaleY(0.85f);
                    tile.animate().alpha(1).scaleX(1).scaleY(1).setDuration(MOVE_MS).setInterpolator(EASE).start();
                    continue;
                }
                CardView old = olds.get(Math.min(i, olds.size() - 1));
                numbers.put(tile, new int[] { old.getCountLeft(), tile.getCountLeft() });
                int[] from = before.get(old);
                int[] to = placeOf(tile);
                tile.setTranslationX(from[0] - to[0]);
                tile.setTranslationY(from[1] - to[1]);
                tile.animate().translationX(0).translationY(0).setDuration(MOVE_MS).setInterpolator(EASE).start();
            }
        }

        // The old tiles that no new tile came from move above the list onto their card's new tile, and fade there
        int[] origin = placeOf(page);
        ViewGroupOverlay overlay = page.getOverlay();
        for (Map.Entry<Integer, List<CardView>> entry : oldByCard.entrySet()) {
            List<CardView> news = newByCard.get(entry.getKey());
            List<CardView> olds = entry.getValue();
            for (int i = news == null ? 0 : news.size(); i < olds.size(); i++) {
                CardView ghost = olds.get(i);
                int[] from = before.get(ghost);
                CardView target = news == null ? null : news.get(news.size() - 1);
                int[] to = target == null ? from : placeOf(target);
                if (target != null) { // it has just been moved back to where it came from, see above
                    to[0] -= Math.round(target.getTranslationX());
                    to[1] -= Math.round(target.getTranslationY());
                    numbers.put(ghost, new int[] { ghost.getCountLeft(), numbers.get(target)[1] });
                }
                fadeAbove(overlay, ghost, from[0] - origin[0], from[1] - origin[1]);
                ghost.animate().translationX(to[0] - from[0]).translationY(to[1] - from[1]).setDuration(MOVE_MS)
                        .setInterpolator(EASE).withEndAction(() -> ghost.animate().alpha(0).setDuration(FADE_MS)
                                .withEndAction(() -> overlay.remove(ghost)).start()).start();
            }
        }
        count(numbers);
        for (View heading : oldHeadings) {
            int[] from = before.get(heading);
            fadeAbove(overlay, heading, from[0] - origin[0], from[1] - origin[1]);
            // Its animator still has the delay with which it came in
            heading.animate().alpha(0).setStartDelay(0).setDuration(MOVE_MS / 2).withEndAction(() -> overlay.remove(heading)).start();
        }
        for (View heading : headings) {
            heading.setAlpha(0);
            heading.animate().alpha(1).setStartDelay(MOVE_MS / 3).setDuration(MOVE_MS).start();
        }
    }

    /** @param numbers the first and the last number of each tile that moves */
    private void count(Map<CardView, int[]> numbers) {
        counting = ValueAnimator.ofFloat(0, 1).setDuration(MOVE_MS);
        counting.setInterpolator(EASE);
        ValueAnimator.AnimatorUpdateListener listener = animation -> {
            for (Map.Entry<CardView, int[]> entry : numbers.entrySet()) {
                int from = entry.getValue()[0], to = entry.getValue()[1];
                int number = Math.round(from + (to - from) * (Float) animation.getAnimatedValue());
                if (number != entry.getKey().getCountLeft())
                    entry.getKey().setCountLeft(number);
            }
        };
        counting.addUpdateListener(listener);
        listener.onAnimationUpdate(counting); // already in the first picture
        counting.start();
    }

    /** Shows a view that is no longer in the list where it was, above the list, so that it can move and fade there */
    private static void fadeAbove(ViewGroupOverlay overlay, View view, int left, int top) {
        int width = view.getWidth(), height = view.getHeight();
        overlay.add(view);
        view.setTranslationX(0);
        view.setTranslationY(0);
        view.layout(left, top, left + width, top + height);
    }

    /** @return the tiles of each card, in their order */
    private static Map<Integer, List<CardView>> byCard(List<CardView> tiles) {
        Map<Integer, List<CardView>> cards = new HashMap<Integer, List<CardView>>();
        for (CardView tile : tiles) {
            int card = tile.getState().c.id;
            List<CardView> list = cards.get(card);
            if (list == null)
                cards.put(card, list = new ArrayList<CardView>());
            list.add(tile);
        }
        return cards;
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
        DisplayMetrics screen = context.getResources().getDisplayMetrics();
        int width = Math.min(screen.widthPixels - dp(32), dp(MAX_WIDTH_DP));
        tiles.addAll(CardTiles.addRows(context, content, CardTiles.count(cards), width, dp(16)));
    }

    private boolean animationsOn() {
        return Settings.Global.getFloat(context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1) > 0;
    }

    private int dp(int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}
