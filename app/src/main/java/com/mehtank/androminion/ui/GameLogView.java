package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import android.content.Context;
import android.graphics.Color;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.vdom.api.GameEvent.EventType;
import com.vdom.comms.Event;
import com.vdom.comms.Event.EType;
import com.vdom.comms.MyCard;

/**
 * The game log: one tile per turn, with everything that happened in it and the cards bought on the right. The newest
 * turn is at the bottom.
 */
public class GameLogView extends ListView {
    /** Cards bought in a turn, in a row */
    private static final int BOUGHT_COLUMNS = 3;
    private static final int BOUGHT_WIDTH_DP = 50;

    /** What the player can see anyway, or doesn't need to know */
    private static final Set<EventType> HIDDEN = EnumSet.of(EventType.GameStarting, EventType.Status, EventType.NewHand,
            EventType.TurnEnd, EventType.NoBuy, EventType.PlayedCard, EventType.CardAddedToHand, EventType.VictoryPoints);

    private static class Line {
        final String text, card;
        int count = 1;

        Line(String text, String card) {
            this.text = text;
            this.card = card;
        }
    }

    private static class Turn {
        final String title, player;
        final int color;
        final List<Line> lines = new ArrayList<Line>();
        /** The cards bought, each once with its number, in the order they were bought */
        final Map<MyCard, Integer> bought = new LinkedHashMap<MyCard, Integer>();

        Turn(String title, String player, int color) {
            this.title = title;
            this.player = player;
            this.color = color;
        }
    }

    private final List<Turn> turns = new ArrayList<Turn>();
    private String boughtCard; // It is gained right after that
    private PlayerNames playerNames;
    private final Adapter adapter = new Adapter();

    public GameLogView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setDivider(null);
        setDividerHeight(Math.round(6 * getResources().getDisplayMetrics().density));
        setSelector(android.R.color.transparent);
        setAdapter(adapter);
    }

    public void setPlayerNames(PlayerNames playerNames) {
        this.playerNames = playerNames;
    }

    public void clear() {
        turns.clear();
        boughtCard = null;
        adapter.notifyDataSetChanged();
    }

    /**
     * @param text see Strings.getStatusText()
     * @param player name of the player whose turn it is
     * @param color colour of this player
     */
    public void add(Event event, String text, String player, int turn, boolean isFleetRound, int color) {
        boolean isFinal = event.gameEventType == EventType.GameOver;
        String rest = null;
        if (isFinal) {
            // "name: points" in the first line, then where the points come from
            String[] parts = text.split("\n", 2);
            turns.add(new Turn(parts[0].trim(), player, color));
            rest = parts.length > 1 ? parts[1] : null;
        } else if (event.b) {
            String title = player + getContext().getString(R.string.turn_header) + turn
                    + (isFleetRound ? getContext().getString(R.string.turn_header_fleet) : "");
            turns.add(new Turn(title, player, color));
            // the first line says that the turn begins, others are about attacks
            rest = text.contains("\n") ? text.substring(text.indexOf('\n') + 1) : null;
        } else if (!turns.isEmpty() && !HIDDEN.contains(event.gameEventType)) {
            rest = text;
        }
        if (rest != null)
            addLines(event, rest);
        if (event.gameEventType == EventType.BuyingCard && event.c != null && !turns.isEmpty()) {
            MyCard card = GameTableViews.findCard(event.c);
            Map<MyCard, Integer> bought = turns.get(turns.size() - 1).bought;
            if (card != null)
                bought.put(card, bought.containsKey(card) ? bought.get(card) + 1 : 1);
        }
        adapter.notifyDataSetChanged();
    }

    private void addLines(Event event, String text) {
        Turn turn = turns.get(turns.size() - 1);
        String card = event.c == null ? null : Strings.getCardName(event.c);
        if (event.t == EType.CARDOBTAINED && card != null && card.equals(boughtCard)) {
            boughtCard = null;
            return;
        }
        boughtCard = event.gameEventType == EventType.BuyingCard ? card : null;

        for (String line : text.split("\n")) {
            line = line.trim();
            if (line.startsWith(turn.player + ": "))
                line = line.substring(turn.player.length() + 2);
            if (line.isEmpty())
                continue;
            Line last = turn.lines.isEmpty() ? null : turn.lines.get(turn.lines.size() - 1);
            if (last != null && last.text.equals(line) && event.gameEventType != EventType.GameOver)
                last.count++;
            else
                turn.lines.add(new Line(line, card));
        }
    }

    /** Scrolls to the newest turn. */
    public void showLatest() {
        post(() -> setSelectionFromTop(turns.size() - 1, 0));
    }

    private class Adapter extends BaseAdapter {
        @Override
        public int getCount() {
            return turns.size();
        }

        @Override
        public Object getItem(int position) {
            return turns.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean isEnabled(int position) {
            return false; // nothing happens on a click
        }

        @Override
        public View getView(int position, View view, ViewGroup parent) {
            Context context = getContext();
            if (view == null) {
                view = LayoutInflater.from(context).inflate(R.layout.view_log_turn, parent, false);
                view.setBackground(new TileDrawable(getResources().getDisplayMetrics().density));
            }
            Turn turn = turns.get(position);
            TileDrawable tile = (TileDrawable) view.getBackground();
            tile.setCard(CardView.getThemeColor(context, R.attr.tileColor), turn.color, turn.color);
            tile.setBorder(CardView.getThemeColor(context, R.attr.tileBorderColor), 1);
            ((TextView) view.findViewById(R.id.title)).setText(turn.title);

            SpannableStringBuilder text = new SpannableStringBuilder();
            int highlight = CardView.getThemeColor(context, R.attr.tableTextColor);
            for (Line line : turn.lines) {
                int start = text.length() + (text.length() > 0 ? 1 : 0);
                text.append(text.length() > 0 ? "\n" : "").append(playerNames.color(line.text, tile.getFillColor(), line.card));
                int card = line.card == null ? -1 : line.text.indexOf(line.card);
                if (card >= 0)
                    text.setSpan(new ForegroundColorSpan(highlight), start + card, start + card + line.card.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                if (line.count > 1)
                    text.append(" \u00d7").append(String.valueOf(line.count));
            }
            TextView lines = (TextView) view.findViewById(R.id.lines);
            lines.setText(text);
            lines.setVisibility(text.length() > 0 ? VISIBLE : GONE);
            showBought((LinearLayout) view.findViewById(R.id.bought), turn.bought);
            return view;
        }
    }

    /** The cards bought as small tiles like in the hand, in rows of three. The same card is shown once with its number. */
    private void showBought(LinearLayout column, Map<MyCard, Integer> bought) {
        column.removeAllViews();
        column.setVisibility(bought.isEmpty() ? GONE : VISIBLE);
        if (bought.isEmpty())
            return;
        Context context = getContext();
        float density = getResources().getDisplayMetrics().density;
        int width = Math.round(BOUGHT_WIDTH_DP * density), gap = Math.round(4 * density);
        CardGroup group = new CardGroup(context, false)
                .setLayout(CardView.hasPictures(context) ? CardGroup.Layout.HAND_PICTURE : CardGroup.Layout.HAND);
        LinearLayout row = null;
        for (Map.Entry<MyCard, Integer> entry : bought.entrySet()) {
            if (row == null || row.getChildCount() == BOUGHT_COLUMNS) {
                row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = column.getChildCount() == 0 ? 0 : gap;
                lp.gravity = Gravity.RIGHT;
                column.addView(row, lp);
            }
            FrameLayout frame = new FrameLayout(context);
            final CardView card = new CardView(context, group, entry.getKey());
            card.setOnClickListener(v -> card.onLongClick(card)); // the details
            frame.addView(card, new FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (entry.getValue() > 1) {
                TextView count = new NumberView(context);
                count.setText("\u00d7" + entry.getValue());
                count.setTextColor(Color.WHITE);
                count.setTextSize(12);
                count.setBackgroundResource(R.drawable.count_badge_picture);
                // Below the name on the right, because what the card gives is at the bottom on the left
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.RIGHT | Gravity.TOP);
                lp.setMargins(0, CardView.getTileHeight(getResources(), 3.4f), gap / 2, 0);
                frame.addView(count, lp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = row.getChildCount() == 0 ? 0 : gap;
            row.addView(frame, lp);
        }
    }
}
