package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import android.content.Context;
import android.graphics.Color;
import android.graphics.RectF;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.ClickableSpan;
import android.text.style.ForegroundColorSpan;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.api.Card;
import com.vdom.api.GameEvent.EventType;
import com.vdom.comms.Event;
import com.vdom.comms.Event.EType;
import com.vdom.comms.MyCard;
import com.vdom.core.Cards;

/**
 * The game log: one tile per turn, with everything that happened in it and the cards bought on the right. The newest
 * turn is at the bottom. A tap on the name of a card shows what it does.
 */
public class GameLogView extends ListView {
    /** Cards bought in a turn, in a row */
    private static final int BOUGHT_COLUMNS = 3;
    private static final int BOUGHT_WIDTH_DP = 50;

    /** What the player can see anyway, or doesn't need to know */
    private static final Set<EventType> HIDDEN = EnumSet.of(EventType.GameStarting, EventType.Status, EventType.NewHand,
            EventType.TurnEnd, EventType.NoBuy, EventType.PlayedCard, EventType.CardAddedToHand, EventType.VictoryPoints);

    private static class Line {
        final String text;
        /** What happened to which card, or null */
        final Card card;
        int count = 1;

        Line(String text, Card card) {
            this.text = text;
            this.card = card;
        }

        String getCardName() {
            return card == null ? null : Strings.getCardName(card);
        }
    }

    /** The name of a card in a line, brighter than the text around it */
    private class CardName extends ClickableSpan {
        private final Card card;
        private final int color;
        private boolean pressed;

        CardName(Card card, int color) {
            this.card = card;
            this.color = color;
        }

        /** Also called by screen readers */
        @Override
        public void onClick(View view) {
            CardGroup group = new CardGroup(getContext(), false);
            new CardView(getContext(), group, GameTableViews.getCard(card)).showDetails(false);
        }

        @Override
        public void updateDrawState(TextPaint paint) {
            paint.setColor(color);
            if (pressed)
                paint.bgColor = color & 0xFFFFFF | PRESSED_ALPHA << 24;
        }
    }

    private static final int PRESSED_ALPHA = 0x40;
    /** How far next to the name of a card a tap still counts */
    private static final int TOUCH_DP = 12;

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
                turn.lines.add(new Line(line, event.c));
        }
    }

    /** Scrolls to the newest turn. */
    public void showLatest() {
        post(() -> setSelectionFromTop(turns.size() - 1, 0));
    }

    /** The cards in the game with their names, the longest first: "Village" isn't the card in "Native Village" */
    private static List<MyCard> getCardsByLength() {
        List<MyCard> cards = new ArrayList<MyCard>(GameTableViews.cardsInPlay);
        Collections.sort(cards, (a, b) -> b.name.length() - a.name.length());
        return cards;
    }

    /**
     * Marks the names of cards in a line that starts here: that of its own card, and those of other cards in the game,
     * e.g. of the card whose effect it is
     */
    private void markCards(SpannableStringBuilder text, int start, Line line, List<MyCard> cards, int color) {
        if (line.card != null)
            markCard(text, start, line.getCardName(), line.card, color, true);
        for (MyCard card : cards) {
            Card c = Cards.cardNameToCard.get(card.originalSafeName);
            if (c != null && !card.name.isEmpty())
                markCard(text, start, card.name, c, color, false);
        }
    }

    /** @param sure whether the line is about this card, so that the name doesn't have to stand on its own */
    private void markCard(SpannableStringBuilder text, int start, String name, Card card, int color, boolean sure) {
        String s = text.toString();
        for (int at = s.indexOf(name, start); at >= 0; at = s.indexOf(name, at + name.length())) {
            int end = at + name.length();
            // Not in the name of a player, or in that of another card
            if (text.getSpans(at, end, ForegroundColorSpan.class).length > 0 || text.getSpans(at, end, CardName.class).length > 0
                    || !sure && !PlayerNames.isWord(s, at, end))
                continue;
            text.setSpan(new CardName(card, color), at, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (sure)
                return;
        }
    }

    /**
     * A tap on the name of a card, or close to it, as the lines are lower than a finger. The rest of the text doesn't
     * take the touch, and when the finger moves on, the log scrolls as usual.
     */
    private final OnTouchListener cardTouch = new OnTouchListener() {
        private CardName name;

        @Override
        public boolean onTouch(View view, MotionEvent event) {
            TextView lines = (TextView) view;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    press(lines, findCard(lines, event.getX(), event.getY()));
                    return name != null;
                case MotionEvent.ACTION_MOVE:
                    if (name != null && findCard(lines, event.getX(), event.getY()) != name)
                        press(lines, null);
                    return true;
                case MotionEvent.ACTION_UP:
                    CardName tapped = name;
                    press(lines, null);
                    if (tapped != null) {
                        SoundEffects.noPhoneSound(lines); // the details have their own
                        lines.playSoundEffect(SoundEffectConstants.CLICK);
                        tapped.onClick(lines);
                    }
                    return true;
                default:
                    press(lines, null);
                    return true;
            }
        }

        private void press(TextView lines, CardName now) {
            if (name != null)
                name.pressed = false;
            name = now;
            if (name != null)
                name.pressed = true;
            lines.invalidate();
        }
    };

    /** @return the name of a card that is closest to this place, or null if none is close */
    private CardName findCard(TextView lines, float x, float y) {
        Layout layout = lines.getLayout();
        if (layout == null || !(lines.getText() instanceof Spanned))
            return null;
        Spanned text = (Spanned) lines.getText();
        x -= lines.getTotalPaddingLeft();
        y -= lines.getTotalPaddingTop();
        float closest = TOUCH_DP * getResources().getDisplayMetrics().density;
        CardName found = null;
        for (CardName name : text.getSpans(0, text.length(), CardName.class)) {
            int start = text.getSpanStart(name), end = text.getSpanEnd(name);
            // A name can go over two lines
            for (int line = layout.getLineForOffset(start); line <= layout.getLineForOffset(end); line++) {
                RectF place = new RectF(line == layout.getLineForOffset(start) ? layout.getPrimaryHorizontal(start) : layout.getLineLeft(line),
                        layout.getLineTop(line),
                        line == layout.getLineForOffset(end) ? layout.getPrimaryHorizontal(end) : layout.getLineRight(line),
                        layout.getLineBottom(line));
                float distance = Math.max(Math.max(place.left - x, x - place.right), Math.max(place.top - y, y - place.bottom));
                if (distance < closest) {
                    closest = Math.max(0, distance);
                    found = name;
                }
            }
        }
        return found;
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
                view.findViewById(R.id.lines).setOnTouchListener(cardTouch);
            }
            Turn turn = turns.get(position);
            TileDrawable tile = (TileDrawable) view.getBackground();
            tile.setCard(CardView.getThemeColor(context, R.attr.tileColor), turn.color, turn.color);
            tile.setBorder(CardView.getThemeColor(context, R.attr.tileBorderColor), 1);
            ((TextView) view.findViewById(R.id.title)).setText(turn.title);

            SpannableStringBuilder text = new SpannableStringBuilder();
            int highlight = CardView.getThemeColor(context, R.attr.tableTextColor);
            List<MyCard> cards = getCardsByLength();
            for (Line line : turn.lines) {
                int start = text.length() + (text.length() > 0 ? 1 : 0);
                text.append(text.length() > 0 ? "\n" : "").append(playerNames.color(line.text, tile.getFillColor(), line.getCardName()));
                markCards(text, start, line, cards, highlight);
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
            SoundEffects.noPhoneSound(card);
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
