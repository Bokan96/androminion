package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.format.DateUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.GameHistory;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.api.Card;
import com.vdom.api.GameType;
import com.vdom.comms.MyCard;
import com.vdom.core.Cards;
import com.vdom.core.Expansion;
import com.vdom.core.RemotePlayer;

/**
 * The games of the history, see GameHistory: when each of them ended, who won and everyone's points. A tap opens a game
 * with the graph of the points, its cards and how long it took, and closes it again.
 */
public class HistoryList extends RecyclerView.Adapter<HistoryList.Row> {
    private static final String CLOSED = "  \u25be", OPEN = "  \u25b4";
    private static final int GRAPH_DP = 150;
    private static final int CARDS_PER_ROW = 5;

    static class Row extends RecyclerView.ViewHolder {
        final TextView result, date, points, preset, length;
        final ViewGroup details, graph;
        final LinearLayout cards;
        final View rematch;

        Row(View view) {
            super(view);
            result = view.findViewById(R.id.result);
            date = view.findViewById(R.id.date);
            points = view.findViewById(R.id.points);
            preset = view.findViewById(R.id.preset);
            details = view.findViewById(R.id.details);
            graph = view.findViewById(R.id.graph);
            cards = view.findViewById(R.id.cards);
            length = view.findViewById(R.id.length);
            rematch = view.findViewById(R.id.rematch);
        }
    }

    public interface OnRematchListener {
        /** The player wants a new game with the cards of this one */
        void onRematch(GameHistory.Game game);
    }

    private final List<GameHistory.Game> games;
    private final OnRematchListener listener;
    private final Set<GameHistory.Game> open = new HashSet<GameHistory.Game>();

    public HistoryList(List<GameHistory.Game> games, OnRematchListener listener) {
        this.games = games;
        this.listener = listener;
    }

    @Override
    public int getItemCount() {
        return games.size();
    }

    @NonNull
    @Override
    public Row onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Row(LayoutInflater.from(parent.getContext()).inflate(R.layout.view_history_game, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Row row, int position) {
        GameHistory.Game game = games.get(position);
        Context context = row.itemView.getContext();
        boolean isOpen = open.contains(game);
        showResult(row.result, game);
        row.date.setText(DateUtils.formatDateTime(context, game.ended,
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_MONTH));
        row.points.setText(getPoints(context, game).append(isOpen ? OPEN : CLOSED));
        row.details.setVisibility(isOpen ? View.VISIBLE : View.GONE);
        row.graph.removeAllViews();
        if (isOpen)
            showDetails(row, game);
        row.rematch.setOnClickListener(v -> listener.onRematch(game));
        SoundEffects.setOnClickListener(row.itemView, v -> {
            if (!open.remove(game))
                open.add(game);
            notifyItemChanged(row.getBindingAdapterPosition(), this); // the same view, so that it doesn't fade
        });
    }

    /** Won or lost for the one person on this device; the names of the winners if there were several, or none */
    private static void showResult(TextView view, GameHistory.Game game) {
        Context context = view.getContext();
        int people = 0;
        boolean won = false;
        StringBuilder winners = new StringBuilder();
        for (GameHistory.Player player : game.players) {
            people += player.isPerson ? 1 : 0;
            won |= player.isPerson && player.isWinner;
            if (player.isWinner)
                winners.append(winners.length() > 0 ? ", " : "").append(player.name);
        }
        view.setText(people != 1 ? context.getString(R.string.history_winner, winners)
                : context.getString(won ? R.string.history_won : R.string.history_lost));
        view.setTextColor(CardView.getThemeColor(context, won ? R.attr.accentColor : R.attr.tableTextColor));
    }

    /** Everyone's points, the winner first, with the names in the colours that their lines in the graph have */
    private static SpannableStringBuilder getPoints(Context context, GameHistory.Game game) {
        List<GameHistory.Player> players = new ArrayList<GameHistory.Player>(game.players);
        Collections.sort(players, (a, b) -> a.isWinner != b.isWinner ? (a.isWinner ? -1 : 1) : Integer.compare(b.points, a.points));
        int background = CardView.getThemeColor(context, R.attr.panelColor);
        SpannableStringBuilder text = new SpannableStringBuilder();
        for (GameHistory.Player player : players) {
            if (text.length() > 0)
                text.append("  \u00b7  ");
            int start = text.length();
            text.append(player.name.replace(' ', '\u00a0')).append('\u00a0').append(String.valueOf(player.points));
            int color = GameTable.getPlayerColor(context.getResources(), game.players.indexOf(player));
            text.setSpan(new ForegroundColorSpan(PlayerNames.getReadable(color, background)), start, start + player.name.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return text;
    }

    private static void showDetails(Row row, GameHistory.Game game) {
        Context context = row.itemView.getContext();
        GameType preset = game.getPreset();
        row.preset.setVisibility(preset != null ? View.VISIBLE : View.GONE);
        if (preset != null)
            row.preset.setText(getPresetName(context, preset));
        if (game.points.length > 0) {
            PointsGraphView graph = new PointsGraphView(context);
            graph.setPoints(game.points);
            row.graph.addView(graph, ViewGroup.LayoutParams.MATCH_PARENT, Math.round(GRAPH_DP * context.getResources().getDisplayMetrics().density));
        }
        showCards(row.cards, game);
        int turns = 0;
        for (GameHistory.Player player : game.players)
            turns = Math.max(turns, player.turns);
        row.length.setText(context.getResources().getQuantityString(R.plurals.final_turns, turns, turns) + "  \u00b7  "
                + context.getString(R.string.final_game_time, DateUtils.formatElapsedTime(game.playTime / 1000)));
    }

    /** @return e.g. "Preset: High Seas · Seaside 2E" */
    private static CharSequence getPresetName(Context context, GameType preset) {
        SpannableStringBuilder text = new SpannableStringBuilder(context.getString(R.string.game_type_preset)).append(": ");
        int start = text.length();
        text.append(Strings.getGameTypeName(preset));
        text.setSpan(new ForegroundColorSpan(CardView.getThemeColor(context, R.attr.accentColor)), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new StyleSpan(Typeface.BOLD), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        for (Expansion expansion : preset.getExpansions())
            text.append("  \u00b7  ").append(Strings.getExpansionName(expansion).replace(' ', '\u00a0'));
        return text;
    }

    /** The names of the cards in boxes of the same size, the Kingdom cards first, then Events and the like in rows of their own */
    private static void showCards(LinearLayout list, GameHistory.Game game) {
        list.removeAllViews();
        List<String> kingdom = new ArrayList<String>(), others = new ArrayList<String>();
        for (String name : game.cards) {
            Card card = Cards.cardNameToCard.get(name);
            (card != null && GlossaryList.isWide(card) ? others : kingdom).add(name);
        }
        addRows(list, kingdom);
        addRows(list, others);
    }

    private static void addRows(LinearLayout list, List<String> names) {
        Context context = list.getContext();
        LinearLayout row = null;
        for (int i = 0; i < names.size(); i++) {
            if (i % CARDS_PER_ROW == 0) {
                row = new LinearLayout(context);
                row.setBaselineAligned(false); // the names may have different sizes
                row.setGravity(Gravity.CENTER_HORIZONTAL); // a row with fewer cards is in the middle
                row.setWeightSum(CARDS_PER_ROW);
                list.addView(row);
            }
            TextView box = (TextView) LayoutInflater.from(context).inflate(R.layout.view_card_name, row, false);
            Card card = Cards.cardNameToCard.get(names.get(i));
            box.setText(card == null ? names.get(i) : Strings.getCardName(card));
            if (card != null) {
                SoundEffects.noPhoneSound(box);
                box.setOnClickListener(v -> showCard(context, card));
            }
            row.addView(box);
        }
    }

    /** What the card does, as after a tap on its name in the log of a game */
    private static void showCard(Context context, Card card) {
        MyCard shown = RemotePlayer.makeMyCard(card, Integer.MAX_VALUE, false, false, false, false, true);
        Strings.localizeMyCard(shown);
        new CardView(context, new CardGroup(context, false), shown).showDetails(false);
    }
}
