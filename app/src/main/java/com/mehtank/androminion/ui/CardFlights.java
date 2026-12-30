package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.comms.GameStatus;
import com.vdom.comms.MyCard;

/**
 * Cards that glide from where they were to where they are now, when the table shows a new status: from the hand to the
 * cards in play, from a pile to the player who gained it, to the trash and so on. Drawn cards come into the hand from the
 * right side of the screen, and discarded ones leave to the left; the deck's icon only pops, see GameTable. The game
 * never waits for them: the table shows the new status at once, only a card that is still on its way is hidden at its
 * place until it arrives. What glides is a picture of the tile above the whole window, so taps go through it.
 * When several cards are played one after the other, such as all Treasures, the rest of the hand stays where it is and
 * only closes up after the last of them, so that each one leaves from its own place.
 * The token of a Victory pile rolls to Trade Route in the same way.
 *
 * For each status, GameTable calls before(), then changes the table, then after(). That compares the cards that are
 * still on the screen with the new ones. The cards start with the next frame, when the new ones have their places.
 */
class CardFlights {
    private static final long FLY_MS = 240, SHIFT_MS = 200, ROLL_MS = 520;
    /** Between the cards of one hand: those that come, and those that go, which are quicker */
    private static final long COME_MS = 40, GO_MS = 15, NEW_HAND_MS = 110;
    /** How long the hand waits for another card to be played before it closes up: longer than the engine takes */
    private static final long HOLD_MS = 300;
    /** More cards at once are only confusing: the others are simply there */
    private static final int MAX_FLIGHTS = 16;
    /** Computer players at the highest speed: with less time between two steps, their cards don't glide */
    private static final long TOO_FAST_MS = 60;
    /** The size of a card in an icon of the top bar or in a player's row, compared to the tile */
    private static final float SMALL = 0.3f;
    private static final Interpolator EASE = new PathInterpolator(0.3f, 0f, 0.2f, 1f);

    /** A place in the window, asked for again in every frame, because rows and board can scroll in the meantime */
    private interface Place {
        /** @return null if it can't be seen */
        Rect get();
    }

    /** A card on the screen before the status changed */
    private static class Old {
        final int id;
        final CardView tile;
        final Rect place;
        /** Its left edge in the row */
        final int left;
        Bitmap picture;

        Old(CardView tile) {
            this.tile = tile;
            this.id = tile.getCard().id;
            this.place = placeNow(tile);
            this.left = tile.getLeft();
        }

        /** Only as long as the tile still shows the old card, which is until the next layout */
        Old takePicture() {
            if (picture == null)
                picture = pictureOf(tile);
            return this;
        }
    }

    /** A card that will glide */
    private class Flight {
        /** The card's picture, or null to take it from the tile at its new place */
        Bitmap picture;
        CardView pictureFrom;
        Place from, to;
        boolean small, startsSmall;
        long delay;
        /** The card's new place: it is hidden there until the card arrives. Null if it doesn't have one. */
        CardRowView row;
        int position;
        /** The icon of the top bar that the card glides into, or null */
        PileIcon pile;
        private boolean expected;
        /** Whether this is a token on its way to Trade Route, which rolls once around */
        boolean isToken;
        /** Whether this is an opponent's card or the viewer's Treasure on its way to the table, where it makes a quiet sound */
        boolean isHeard;

        private ImageView ghost;
        private ValueAnimator animator;

        /** The card glides to this place in the row, or to another one if the row changes, see redirect() */
        Flight into(CardRowView row, int position) {
            this.row = row;
            this.position = position;
            to = () -> {
                CardView tile = row.getTile(this.position);
                return tile == null || !row.isShown() ? null : placeOf(tile);
            };
            return this;
        }

        void start() {
            Rect start = from.get(), end = to.get();
            CardView tile = row == null ? null : row.getTile(position);
            if (picture == null && pictureFrom == null)
                pictureFrom = tile;
            if (picture == null && pictureFrom != null)
                picture = pictureOf(pictureFrom);
            if (start == null || end == null || picture == null) {
                land();
                return;
            }
            if (row != null)
                row.hide(position);
            ghost = new ImageView(top);
            ghost.setScaleType(ImageView.ScaleType.FIT_XY);
            ghost.setImageBitmap(picture);
            ghost.layout(0, 0, picture.getWidth(), picture.getHeight());
            ghost.setAlpha(0f); // not 0, which would mean ImageView.setAlpha(int)
            getSky().getOverlay().add(ghost);
            running.add(this);
            if (pile != null) {
                expected = true;
                delay += pile.expect(); // the icon opens first
            }

            animator = ValueAnimator.ofFloat(0, 1);
            animator.setDuration(isToken ? ROLL_MS : FLY_MS);
            animator.setStartDelay(delay);
            animator.setInterpolator(EASE);
            animator.addUpdateListener(a -> show(start, (Float) a.getAnimatedValue()));
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    end();
                }
            });
            if (delay == 0 || !startsSmall)
                show(start, 0); // a card waits where it is
            animator.start();
        }

        private void show(Rect start, float part) {
            Rect end = to.get();
            if (end == null)
                end = start;
            float startWidth = start.width() * (startsSmall ? SMALL : 1), endWidth = end.width() * (small ? SMALL : 1);
            float width = startWidth + (endWidth - startWidth) * part;
            float scale = width / picture.getWidth();
            float x = start.exactCenterX() + (end.exactCenterX() - start.exactCenterX()) * part;
            float y = start.exactCenterY() + (end.exactCenterY() - start.exactCenterY()) * part;
            ghost.setScaleX(scale);
            ghost.setScaleY(scale);
            ghost.setTranslationX(x - picture.getWidth() / 2f);
            ghost.setTranslationY(y - picture.getHeight() / 2f);
            if (isToken)
                ghost.setRotation(end.left < start.left ? -360 * part : 360 * part);
            // Out of an icon and into one, the card fades
            float alpha = 1;
            if (startsSmall)
                alpha = Math.min(1, 0.2f + part * 3);
            if (small)
                alpha = Math.min(alpha, (1 - part) * 3);
            ghost.setAlpha(alpha);
        }

        private void end() {
            if (!running.remove(this))
                return;
            land();
            getSky().getOverlay().remove(ghost);
        }

        private void land() {
            if (row != null)
                row.reveal(position);
            if (pile != null && expected)
                pile.arrive();
            else if (pile != null)
                pile.bump();
            if (isHeard)
                SoundEffects.play(top, SoundEffects.Sound.PLACE);
            if (isToken && tokensOnWay > 0)
                showTokensOnWay(tokensOnWay - 1);
        }
    }

    private final Activity top;
    private final View table;
    private final CardRowView handRow, playedRow;
    private final PileIcon deck, trash;
    private final LinearLayout players;
    private final GridView[] piles;

    private final List<Flight> running = new ArrayList<Flight>();
    /** The cards that glide from the next frame on, with the cards of the hand that move aside for them */
    private final List<Flight> waiting = new ArrayList<Flight>();
    private final Map<Integer, Rect> shifts = new HashMap<Integer, Rect>();
    private long waitingSince;

    /** What was on the screen before the status that comes next, or null if nothing has to glide */
    private List<Old> oldHand, oldPlayed;
    private int[] oldOwned, oldTrash, oldTokens;
    /** Tokens that Trade Route has got, but that are still rolling there or about to */
    private int tokensOnWay;
    /** The tokens of the piles since the last status, see GameStatus.pileTradeRouteTokens */
    private int[] tokens;
    /** The cards that the rows show since the last status, and whose cards are in play */
    private int[] lastHand = {}, lastPlayed = {};
    /** All cards that the viewer had then */
    private int[] lastOwned = {};
    /** The cards of oldPlayed */
    private int[] shownPlayed = {};
    private int playedBy;
    /** Cards in play that went to the trash; they stay in the row, greyed out, until the end of the turn */
    private final List<Integer> trashedInPlay = new ArrayList<Integer>();
    private long lastStatus;
    private boolean quiet;
    private final Runnable closeUp = this::closeUp;

    /** What players have gained and trashed since the last status: card and player */
    private final List<int[]> gained = new ArrayList<int[]>(), trashed = new ArrayList<int[]>();

    /**
     * @param players the rows of the players, in their order
     * @param piles where the piles are
     */
    CardFlights(Activity top, View table, CardRowView handRow, CardRowView playedRow, PileIcon deck, PileIcon trash, LinearLayout players, GridView[] piles) {
        this.top = top;
        this.table = table;
        this.handRow = handRow;
        this.playedRow = playedRow;
        this.deck = deck;
        this.trash = trash;
        this.players = players;
        this.piles = piles;
    }

    /** A player has gained a card; its status comes next */
    void noteGained(int card, int player) {
        gained.add(new int[] { card, player });
    }

    /** A player has trashed a card; its status comes next */
    void noteTrashed(int card, int player) {
        trashed.add(new int[] { card, player });
    }

    /** @return whether a card is about to glide into the trash, whose icon then moves */
    boolean bringsTrash() {
        return oldHand != null && !trashed.isEmpty();
    }

    /** @return whether a card that this player has gained will arrive at the deck's icon, which then moves */
    boolean bringsGain(int player) {
        for (Flight flight : running) {
            if (flight.pile == deck)
                return true;
        }
        return oldHand != null && hasGained(player);
    }

    /** @return whether this player has gained a card since the last status */
    boolean hasGained(int player) {
        for (int[] note : gained) {
            if (note[1] == player)
                return true;
        }
        return false;
    }

    /** The next status is another person's, or of another game: nothing glides, and what does now stops */
    void beQuiet() {
        quiet = true;
        finish(null);
        release();
    }

    /** Something else comes in front of the table, above which no card may glide */
    void stop() {
        waiting.clear();
        shifts.clear();
        finish(null);
        release();
        showTokensOnWay(0);
    }

    /**
     * Before the table shows another status
     * @param on whether cards glide at all
     * @param owned all cards of the person who looks at the table
     * @param tokens see GameStatus.pileTradeRouteTokens
     */
    void before(boolean on, int[] owned, int[] trashPile, int[] tokens) {
        if (!on || quiet) {
            finish(null);
            oldHand = oldPlayed = null;
            return;
        }
        if (oldHand != null && waitingSince != 0)
            return; // two at once: the screen still shows what was there before the first one
        oldHand = getOld(handRow);
        oldPlayed = getOld(playedRow);
        shownPlayed = new int[oldPlayed.size()];
        for (int i = 0; i < shownPlayed.length; i++)
            shownPlayed[i] = oldPlayed.get(i).id;
        oldOwned = owned;
        oldTrash = trashPile;
        oldTokens = tokens;
    }

    private static List<Old> getOld(CardRowView row) {
        List<Old> old = new ArrayList<Old>();
        if (row.isShown()) { // a hidden row keeps the tiles of the cards it had
            for (CardView tile : row.getTiles())
                old.add(new Old(tile));
        }
        return old;
    }

    /**
     * After the table has got another status, but before its layout
     * @param newHand whether the player has discarded the whole hand and drawn another one
     * @param owned all cards of the person who looks at the table, who is the viewer
     */
    void after(GameStatus gs, boolean newHand, int viewer, int[] owned) {
        int[] hand = plain(gs.myHand), played = plain(gs.playedCards);
        boolean mine = gs.whoseTurn == viewer;
        boolean added = startsWith(played, lastPlayed);
        long now = SystemClock.uptimeMillis();
        boolean tooFast = !mine && now - lastStatus < TOO_FAST_MS;
        lastStatus = now;
        // Cards that glide to a place where there is another card now
        if (newHand && mine)
            finish(handRow);
        else if (!Arrays.equals(hand, lastHand))
            redirect(lastHand, hand);
        if (!added)
            finish(playedRow);

        if (!quiet && (newHand && mine && hand.length > 0 || hasDrawn(hand, owned)))
            SoundEffects.play(top, SoundEffects.Sound.DRAW);

        tokens = gs.pileTradeRouteTokens;
        boolean on = oldHand != null;
        waiting.clear();
        shifts.clear();
        tokensOnWay = 0;
        for (Flight flight : running)
            tokensOnWay += flight.isToken ? 1 : 0;
        if (on && !tooFast) {
            plan(gs, hand, played, startsWith(played, shownPlayed), newHand && mine, mine, viewer, owned);
        } else {
            release();
            if (on) {
                finish(null);
                if (!trashed.isEmpty())
                    trash.bump();
                if (bringsGain(viewer))
                    deck.bump();
                if (added && played.length > shownPlayed.length)
                    SoundEffects.play(top, SoundEffects.Sound.PLACE);
            }
        }
        tellTokensOnWay();
        if (!waiting.isEmpty() || !shifts.isEmpty())
            startWithNextFrame(); // the notes are kept until then, for a status that may still come before it
        else
            forget();
        if (!added)
            trashedInPlay.clear();
        if (played.length > 0)
            playedBy = gs.whoseTurn;
        lastHand = hand;
        lastPlayed = played;
        lastOwned = owned;
        quiet = false;
    }

    /** @return whether a card is new in the viewer's hand, but not one that was gained or came from another player */
    private boolean hasDrawn(int[] hand, int[] owned) {
        for (int card : hand) {
            if (count(hand, card) > count(lastHand, card) && count(owned, card) <= count(lastOwned, card))
                return true;
        }
        return false;
    }

    private void forget() {
        oldHand = oldPlayed = null;
        gained.clear();
        trashed.clear();
    }

    /** The hand has changed while cards were on their way there: they fly on to their new places */
    private void redirect(int[] before, int[] now) {
        int[] places = new int[before.length];
        Arrays.fill(places, -1);
        for (int i = 0; i < now.length; i++) {
            for (int j = 0; j < before.length; j++) {
                if (places[j] < 0 && before[j] == now[i]) {
                    places[j] = i;
                    break;
                }
            }
        }
        Set<Integer> hidden = new HashSet<Integer>();
        for (Flight flight : new ArrayList<Flight>(running)) {
            if (flight.row != handRow)
                continue;
            int place = flight.position < places.length ? places[flight.position] : -1;
            if (place < 0) {
                flight.animator.cancel(); // no longer in the hand
                continue;
            }
            flight.position = place;
            hidden.add(place);
        }
        handRow.hideOnly(hidden);
    }

    private void plan(GameStatus gs, int[] hand, int[] played, boolean added, boolean newHand, boolean mine, int viewer, int[] owned) {
        // The cards that have left the hand, and the places of those that have come into it
        List<Old> gone = new ArrayList<Old>(oldHand);
        List<Integer> come = new ArrayList<Integer>();
        int[] places = new int[hand.length];
        boolean moves = hand.length != oldHand.size();
        // Of identical cards, the first one leaves, so that several Coppers go up next to each other
        boolean fewer = hand.length < oldHand.size();
        for (int n = 0; n < hand.length; n++) {
            int i = fewer ? hand.length - 1 - n : n;
            moves = moves || oldHand.get(i).id != hand[i];
            Old stays = newHand ? null : fewer ? takeLast(gone, hand[i]) : take(gone, hand[i]);
            if (stays == null) {
                come.add(fewer ? 0 : come.size(), i);
            } else {
                shifts.put(i, stays.place);
                places[i] = stays.left;
            }
        }
        if (!moves)
            shifts.clear();

        // Cards that have just been played. A negative number is a card that was already in play, or is played again.
        List<Old> before = new ArrayList<Old>(oldPlayed);
        boolean fromMyHand = false;
        for (int i = 0; i < played.length; i++) {
            boolean isNew = added ? i >= shownPlayed.length : take(before, played[i]) == null;
            if (!isNew || gs.playedCards[i] < 0)
                continue;
            Old fromHand = mine ? take(gone, played[i]) : null;
            fromMyHand |= fromHand != null;
            Flight flight = add(fromHand != null ? at(fromHand.place) : handOf(gs.whoseTurn), null).into(playedRow, i);
            flight.isHeard = !mine || GameTableViews.intToMyCard(played[i]).isTreasure;
            if (fromHand != null)
                flight.picture = fromHand.takePicture().picture;
            else if (mine)
                flight.from = beside(flight.to, true); // e.g. from the deck
            else
                flight.startsSmall = true;
        }

        // The next one may follow at once
        if (mine && !newHand && come.isEmpty() && (fromMyHand || handRow.isHeld())) {
            handRow.holdPlaces(places);
            if (fromMyHand) {
                handRow.removeCallbacks(closeUp);
                handRow.postDelayed(closeUp, HOLD_MS);
            }
        } else {
            release();
        }

        for (int[] note : trashed) {
            Old source = note[1] == viewer ? take(gone, note[0]) : null;
            if (source == null && note[1] == gs.whoseTurn) {
                source = find(oldPlayed, note[0]);
                if (source != null)
                    trashedInPlay.add(note[0]);
            }
            Flight flight = add(source != null ? at(source.place) : note[1] == viewer ? icon(deck) : player(note[1]), icon(trash));
            if (source != null)
                flight.picture = source.takePicture().picture;
            else
                flight.pictureFrom = findPile(note[0]);
            flight.startsSmall = source == null;
            flight.small = true;
            flight.pile = trash;
        }

        for (int[] note : gained) {
            CardView pile = findPile(note[0]);
            boolean fromTrash = count(oldTrash, note[0]) > count(gs.trashPile, note[0]);
            Integer place = null;
            for (Integer i : come) {
                if (note[1] == viewer && hand[i] == note[0])
                    place = i;
            }
            come.remove(place);
            Flight flight = add(fromTrash ? icon(trash) : onBoard(pile), note[1] == viewer ? icon(deck) : player(note[1]));
            flight.pictureFrom = pile;
            flight.startsSmall = fromTrash;
            flight.small = place == null;
            if (place != null)
                flight.into(handRow, place);
            else if (note[1] == viewer)
                flight.pile = deck;
        }

        // Discarded cards leave the screen. Not a card that was given away, e.g. with Masquerade.
        int number = 0;
        for (Old card : gone) {
            if (count(owned, card.id) < count(oldOwned, card.id))
                continue;
            Flight flight = add(at(card.place), beside(at(card.place), false));
            flight.picture = card.takePicture().picture;
            flight.delay = GO_MS * number++;
        }
        // At the end of the turn, so do the cards in play, but another player's go to that player's row
        if (!added) {
            for (Old card : before) {
                if (trashedInPlay.remove((Integer) card.id))
                    continue;
                Flight flight = add(at(card.place), playedBy == viewer ? beside(at(card.place), false) : player(playedBy));
                flight.picture = card.takePicture().picture;
                flight.small = playedBy != viewer;
                flight.delay = GO_MS * number++;
            }
        }

        // The first card of a Victory pile brings its token to Trade Route
        int tradeRoute = getTradeRoute();
        for (int i = 0; tradeRoute >= 0 && oldTokens != null && i < oldTokens.length && i < tokens.length; i++) {
            CardView pile = i != tradeRoute && oldTokens[i] > tokens[i] ? findPile(i) : null;
            if (pile == null)
                continue;
            Rect place = token(i).get();
            Flight flight = add(at(place), token(tradeRoute));
            flight.picture = pictureOf(pile.getTradeRouteToken()); // the tile still has it
            flight.isToken = true;
            tokensOnWay++;
        }

        number = 0;
        for (int i : come) {
            if (!newHand && count(owned, hand[i]) > count(oldOwned, hand[i]))
                continue; // from another player
            Flight flight = add(null, null).into(handRow, i);
            flight.from = beside(flight.to, true);
            flight.delay = COME_MS * number++ + (newHand ? NEW_HAND_MS : 0);
        }
        Collections.rotate(waiting, number); // these first, because only MAX_FLIGHTS cards glide at once
    }

    private Flight add(Place from, Place to) {
        Flight flight = new Flight();
        flight.from = from;
        flight.to = to;
        waiting.add(flight);
        return flight;
    }

    /** @return the number of the card Trade Route, or -1 if the game doesn't have it */
    private static int getTradeRoute() {
        for (MyCard card : GameTableViews.cardsInPlay) {
            if (CardView.isTradeRoute(card))
                return card.id;
        }
        return -1;
    }

    /** The piles need to know it before their next layout */
    private void tellTokensOnWay() {
        for (GridView grid : piles) {
            if (grid.getAdapter() instanceof CardGroup)
                ((CardGroup) grid.getAdapter()).setTokensOnWay(tokensOnWay);
        }
    }

    /** One or all have arrived, without another layout */
    private void showTokensOnWay(int number) {
        boolean arrived = number < tokensOnWay;
        tokensOnWay = number;
        tellTokensOnWay();
        int card = arrived ? getTradeRoute() : -1;
        CardView tile = card < 0 ? null : findPile(card);
        if (tile == null || tokens == null || card >= tokens.length)
            return;
        tile.setPileTradeRouteTokens(tokens[card], number);
        tile.popTradeRouteToken();
    }

    /** The hand has kept the places of the cards that were played, see HOLD_MS: now the others move together */
    private void closeUp() {
        if (!handRow.isHeld())
            return;
        if (waitingSince != 0) { // another status is about to show
            handRow.postDelayed(closeUp, HOLD_MS);
            return;
        }
        List<CardView> tiles = handRow.getTiles();
        for (int i = 0; i < tiles.size(); i++)
            shifts.put(i, placeNow(tiles.get(i)));
        handRow.release();
        withNextFrame(() -> shiftHand(false));
    }

    /** The hand closes up without gliding, or together with what comes next */
    private void release() {
        handRow.removeCallbacks(closeUp);
        handRow.release();
    }

    private void startWithNextFrame() {
        if (waitingSince != 0)
            return;
        waitingSince = SystemClock.uptimeMillis();
        withNextFrame(this::startWaiting);
    }

    private void withNextFrame(Runnable action) {
        table.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                table.getViewTreeObserver().removeOnPreDrawListener(this);
                action.run();
                return true;
            }
        });
        table.invalidate();
    }

    /** The table has its new layout, but it hasn't been drawn yet */
    private void startWaiting() {
        // The app was in the background: that is old news
        boolean late = SystemClock.uptimeMillis() - waitingSince > 500;
        List<Flight> flights = new ArrayList<Flight>(waiting);
        waiting.clear();
        waitingSince = 0;
        forget();
        for (Flight flight : flights) {
            if (late || running.size() >= MAX_FLIGHTS)
                flight.land();
            else
                flight.start();
        }
        shiftHand(late);
    }

    /** The cards that stay in the hand glide from where they were to their new places */
    private void shiftHand(boolean late) {
        for (int i = 0; !shifts.isEmpty() && i < handRow.getTiles().size(); i++) {
            CardView tile = handRow.getTile(i);
            Rect old = late || handRow.isHidden(i) ? null : shifts.get(i);
            int distance = old == null ? 0 : old.left - placeOf(tile).left;
            if (distance == 0 && tile.getTranslationX() == 0)
                continue;
            tile.setTranslationX(distance);
            tile.animate().translationX(0).setDuration(distance == 0 ? 0 : SHIFT_MS).setInterpolator(EASE).start();
        }
        shifts.clear();
    }

    /** Cards on their way to this row, or all with null, are there at once */
    void finish(CardRowView row) {
        for (Flight flight : new ArrayList<Flight>(running)) {
            if (row == null || flight.row == row)
                flight.animator.cancel(); // which ends it, see end()
        }
    }

    // ------------------------------------------------------------------ places

    /** @return the view above which the cards glide: the whole window, with the top bar */
    private ViewGroup getSky() {
        return (ViewGroup) top.getWindow().getDecorView();
    }

    private static Place at(Rect place) {
        return () -> place;
    }

    private static Place onBoard(CardView pile) {
        return () -> {
            Rect visible = new Rect();
            if (pile == null || !pile.isShown() || !pile.getGlobalVisibleRect(visible) || visible.height() < pile.getHeight() / 2)
                return null; // scrolled out of sight
            return placeOf(pile);
        };
    }

    /** The token on a pile */
    private Place token(int card) {
        return () -> {
            CardView pile = findPile(card);
            View token = onBoard(pile).get() == null ? null : pile.getTradeRouteToken();
            return token == null || token.getVisibility() == View.GONE || token.getWidth() == 0 ? null : placeOf(token);
        };
    }

    /** Just outside the screen, at the height of another place */
    private Place beside(Place place, boolean right) {
        return () -> {
            Rect there = place.get();
            if (there == null)
                return null;
            Rect outside = new Rect(there);
            outside.offsetTo(right ? getSky().getWidth() : -there.width(), there.top);
            return outside;
        };
    }

    /** In the middle of an icon, as wide as a card in the hand, see SMALL */
    private Place icon(PileIcon icon) {
        return () -> icon.getView().isShown() ? around(icon.getView(), 0.5f) : null;
    }

    /** At the icon in a player's row with the number of cards in the hand */
    private Place handOf(int player) {
        return () -> {
            View row = players.getChildAt(player), icon = row == null ? null : row.findViewById(R.id.countsHand);
            return icon != null && icon.isShown() && icon.getWidth() > 0 ? around(icon, 0.5f) : player(player).get();
        };
    }

    /** At the newest label of a player's row, or where the first one will be, see CardAnimator */
    private Place player(int player) {
        return () -> {
            View row = players.getChildAt(player);
            ViewGroup labels = row == null || !row.isShown() ? null : (ViewGroup) row.findViewById(R.id.labels);
            if (labels == null)
                return null;
            View newest = CardAnimator.getNewest(labels);
            Rect there = newest != null && newest.getWidth() > 0 ? around(newest, 0.5f) : around(labels, 0);
            if (newest != null)
                there.offset(-Math.round(newest.getTranslationX()), 0); // it is still on its way there
            return there;
        };
    }

    /** @param part 0 is the left edge of the view, 1 its right edge */
    private Rect around(View view, float part) {
        int[] corner = new int[2];
        view.getLocationInWindow(corner);
        int width = handRow.getTileWidth();
        int x = corner[0] + Math.round(view.getWidth() * view.getScaleX() * part), y = corner[1] + Math.round(view.getHeight() * view.getScaleY() / 2);
        return new Rect(x - width / 2, y - width / 2, x - width / 2 + width, y - width / 2 + width);
    }

    /** @return where the tile belongs, also while it is raised or moves aside */
    private static Rect placeOf(View tile) {
        int[] corner = new int[2];
        tile.getLocationInWindow(corner);
        int left = corner[0] - Math.round(tile.getTranslationX()), top = corner[1] - Math.round(tile.getTranslationY());
        return new Rect(left, top, left + tile.getWidth(), top + tile.getHeight());
    }

    /** @return where the tile is right now */
    private static Rect placeNow(View tile) {
        Rect place = placeOf(tile);
        place.offset(Math.round(tile.getTranslationX()), Math.round(tile.getTranslationY()));
        return place;
    }

    private static Bitmap pictureOf(View view) {
        if (view.getWidth() == 0 || view.getHeight() == 0)
            return null;
        Bitmap picture = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(picture);
        canvas.translate(-view.getScrollX(), -view.getScrollY()); // the token is a text of one line, which Android scrolls
        view.draw(canvas);
        return picture;
    }

    private CardView findPile(int card) {
        for (GridView grid : piles) {
            for (int i = 0; grid.getVisibility() == View.VISIBLE && i < grid.getChildCount(); i++) {
                View child = grid.getChildAt(i);
                if (child instanceof CardView && ((CardView) child).getCard() != null && ((CardView) child).getCard().id == card)
                    return (CardView) child;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ cards

    /** @return the numbers of the cards; a negative one is a card that is greyed out */
    private static int[] plain(int[] cards) {
        int[] plain = cards == null ? new int[0] : cards.clone();
        for (int i = 0; i < plain.length; i++)
            plain[i] = Math.abs(plain[i]);
        return plain;
    }

    private static boolean startsWith(int[] cards, int[] start) {
        for (int i = 0; i < start.length; i++) {
            if (i >= cards.length || cards[i] != start[i])
                return false;
        }
        return true;
    }

    private static int count(int[] cards, int card) {
        int count = 0;
        for (int i = 0; cards != null && i < cards.length; i++) {
            if (cards[i] == card)
                count++;
        }
        return count;
    }

    private static Old find(List<Old> cards, int card) {
        for (int i = cards.size() - 1; i >= 0; i--) {
            if (cards.get(i).id == card)
                return cards.get(i);
        }
        return null;
    }

    /** @return the last of these cards, which is taken out of the list, or null if there is none */
    private static Old takeLast(List<Old> cards, int card) {
        Old last = find(cards, card);
        cards.remove(last);
        return last;
    }

    /** @return the first of these cards, which is taken out of the list, or null if there is none */
    private static Old take(List<Old> cards, int card) {
        for (int i = 0; i < cards.size(); i++) {
            if (cards.get(i).id == card)
                return cards.remove(i);
        }
        return null;
    }
}
