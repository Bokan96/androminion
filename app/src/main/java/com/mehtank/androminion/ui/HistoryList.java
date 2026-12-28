package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.format.DateUtils;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.GameHistory;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.Cards;
import com.vdom.core.RemotePlayer;

/**
 * The games of the history, see GameHistory: when each of them ended, who won and everyone's points. A tap opens a game
 * with the graph of the points, its cards and how long it took, and closes it again.
 */
public class HistoryList extends RecyclerView.Adapter<HistoryList.Row> {
    private static final String CLOSED = "  \u25be", OPEN = "  \u25b4";
    private static final int GRAPH_DP = 150;

    static class Row extends RecyclerView.ViewHolder {
        final TextView result, date, points, cards, length;
        final ViewGroup details, graph;

        Row(View view) {
            super(view);
            result = view.findViewById(R.id.result);
            date = view.findViewById(R.id.date);
            points = view.findViewById(R.id.points);
            details = view.findViewById(R.id.details);
            graph = view.findViewById(R.id.graph);
            cards = view.findViewById(R.id.cards);
            length = view.findViewById(R.id.length);
            cards.setMovementMethod(LinkMovementMethod.getInstance());
        }
    }

    private final List<GameHistory.Game> games;
    private final Set<GameHistory.Game> open = new HashSet<GameHistory.Game>();

    public HistoryList(List<GameHistory.Game> games) {
        this.games = games;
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
        row.itemView.setOnClickListener(v -> {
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
        if (game.points.length > 0) {
            PointsGraphView graph = new PointsGraphView(context);
            graph.setPoints(game.points);
            row.graph.addView(graph, ViewGroup.LayoutParams.MATCH_PARENT, Math.round(GRAPH_DP * context.getResources().getDisplayMetrics().density));
        }
        SpannableStringBuilder cards = new SpannableStringBuilder();
        for (String name : game.cards) {
            Card card = Cards.cardNameToCard.get(name);
            if (cards.length() > 0)
                cards.append(", ");
            int start = cards.length();
            cards.append(card == null ? name : Strings.getCardName(card));
            if (card != null)
                cards.setSpan(new CardLink(context, card), start, cards.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        row.cards.setText(cards);
        int turns = 0;
        for (GameHistory.Player player : game.players)
            turns = Math.max(turns, player.turns);
        row.length.setText(context.getResources().getQuantityString(R.plurals.final_turns, turns, turns) + "  \u00b7  "
                + context.getString(R.string.final_game_time, DateUtils.formatElapsedTime(game.playTime / 1000)));
    }

    /** The name of a card: a tap shows what it does, as in the log of a game */
    private static class CardLink extends ClickableSpan {
        private final Context context;
        private final Card card;

        CardLink(Context context, Card card) {
            this.context = context;
            this.card = card;
        }

        @Override
        public void onClick(@NonNull View view) {
            MyCard shown = RemotePlayer.makeMyCard(card, Integer.MAX_VALUE, false, false, false, false, true);
            Strings.localizeMyCard(shown);
            new CardView(context, new CardGroup(context, false), shown).showDetails(false);
        }

        @Override
        public void updateDrawState(@NonNull TextPaint paint) {
            // looks like the text around it
        }
    }
}
