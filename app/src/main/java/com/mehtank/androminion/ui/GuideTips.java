package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.SpannableStringBuilder;
import android.view.View;
import android.view.ViewGroup;

import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;
import com.vdom.comms.SelectCardOptions;

/**
 * The short tips of somebody's first game. Each comes once, when the game waits for a step that it is about, and points
 * at its place on the table. The first start of a new installation asks whether they should come, see MenuActivity, and
 * How to Play has a switch for them, see RulesActivity.
 */
public class GuideTips {
    private static final String PREF_ON = "guide_tips", PREF_SEEN = "guide_tips_seen";
    /** Not more than this many at one step, one after the other. The one about the turn belongs to the one about the hand. */
    private static final int MAX_AT_ONCE = 2;
    /** The first cards of a turn have arrived by then, and the banner "Your turn" is gone */
    private static final long WAIT_MS = 350, WAIT_FOR_BANNER_MS = 1250;
    /** The end of the game is worth a tip from this turn on, or when a Province is close */
    private static final int LATE_TURN = 5;

    enum Tip {
        HAND(R.string.guide_hand), TURN(R.string.guide_turn), TREASURES(R.string.guide_treasures), HOLD(R.string.guide_hold), BUY(R.string.guide_buy),
        ACTIONS(R.string.guide_actions), DISCARD(R.string.guide_discard), PLAYERS(R.string.guide_players), END(R.string.guide_end);

        final int text;

        Tip(int text) {
            this.text = text;
        }
    }

    /** What the tips have to know about the game */
    interface Table {
        /** @return the place that a tip is about */
        View getPlace(Tip tip);

        /** @return what the tip mentions, see TipView.Targets */
        List<List<View>> getTargets(Tip tip);

        /** @return the panel with the buttons and the hand, which a tip about the cards above it doesn't cover */
        View getBottomPanel();

        boolean hasDiscarded();

        int getTurn();
    }

    private final Activity top;
    private final Table table;
    private final List<Tip> waiting = new ArrayList<Tip>();
    private final Runnable showNext = this::showNext;
    private TipView shown;
    private Tip shownTip;

    GuideTips(Activity top, Table table) {
        this.top = top;
        this.table = table;
    }

    public static boolean areOn(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context).getBoolean(PREF_ON, false);
    }

    /** Switched on again, all of them come once more. */
    public static void setOn(Context context, boolean on) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putBoolean(PREF_ON, on).remove(PREF_SEEN).apply();
    }

    /** The game waits for a usual step of a turn: an Action, the Treasures or a card to buy. */
    void onStep(SelectCardOptions step, boolean bannerShown) {
        hide();
        if (!areOn(top))
            return;
        Tip[] tips;
        if (step.isActionPhase)
            tips = new Tip[] { Tip.HAND, Tip.TURN, Tip.ACTIONS, Tip.DISCARD, Tip.PLAYERS };
        else if (step.isTreasurePhase)
            tips = new Tip[] { Tip.HAND, Tip.TURN, Tip.TREASURES, Tip.DISCARD, Tip.PLAYERS };
        else if (step.isBuyPhase)
            tips = new Tip[] { Tip.HOLD, Tip.BUY, Tip.END };
        else
            return;
        Set<String> seen = getSeen();
        for (Tip tip : tips) {
            if (waiting.size() < (waiting.contains(Tip.TURN) ? MAX_AT_ONCE + 1 : MAX_AT_ONCE) && !seen.contains(tip.name()) && isTimeFor(tip))
                waiting.add(tip);
        }
        if (!waiting.isEmpty())
            getScreen().postDelayed(showNext, bannerShown ? WAIT_FOR_BANNER_MS : WAIT_MS);
    }

    private boolean isTimeFor(Tip tip) {
        switch (tip) {
        case DISCARD:
        case PLAYERS: // both after the first turn
            return table.hasDiscarded();
        case END:
            return table.getTurn() >= LATE_TURN;
        default:
            return true;
        }
    }

    /** The step is done, or something else covers the table. What was shown has been seen, the others come later. */
    void hide() {
        getScreen().removeCallbacks(showNext);
        waiting.clear();
        close();
    }

    private void close() {
        if (shown == null)
            return;
        getScreen().removeView(shown);
        shown = null;
        noteSeen(shownTip);
    }

    private void showNext() {
        close();
        if (waiting.isEmpty())
            return;
        shownTip = waiting.remove(0);
        final Tip tip = shownTip;
        shown = new TipView(top, getText(tip), table.getPlace(tip), () -> table.getTargets(tip), tip == Tip.HOLD, table.getBottomPanel(), this::showNext, () -> {
            hide();
            setOn(top, false);
        });
        getScreen().addView(shown, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** @return the text, with the icons of the top bar after the words for them */
    private CharSequence getText(Tip tip) {
        SpannableStringBuilder text = new SpannableStringBuilder(top.getString(tip.text));
        IconSpan.replace(top, text, "{action}", R.drawable.symbol_action);
        IconSpan.replace(top, text, "{buy}", R.drawable.symbol_buy);
        return text;
    }

    /** @return the whole window, as some tips are about the top bar */
    private ViewGroup getScreen() {
        return (ViewGroup) top.getWindow().getDecorView();
    }

    private Set<String> getSeen() {
        return new HashSet<String>(PreferenceManager.getDefaultSharedPreferences(top).getStringSet(PREF_SEEN, new HashSet<String>()));
    }

    private void noteSeen(Tip tip) {
        Set<String> seen = getSeen();
        seen.add(tip.name());
        SharedPreferences.Editor edit = PreferenceManager.getDefaultSharedPreferences(top).edit().putStringSet(PREF_SEEN, seen);
        if (seen.size() == Tip.values().length)
            edit.putBoolean(PREF_ON, false);
        edit.apply();
    }
}
