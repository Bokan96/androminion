package com.mehtank.androminion.ui;

import android.os.SystemClock;

import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;

import android.graphics.drawable.ColorDrawable;

import android.widget.PopupWindow;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.Resources;
import android.text.Html;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.text.method.LinkMovementMethod;
import android.text.style.ForegroundColorSpan;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.AdapterView;
import android.widget.AdapterView.OnItemClickListener;
import android.widget.AdapterView.OnItemLongClickListener;
import android.widget.Button;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.content.res.Configuration;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;


import androidx.core.view.ViewCompat;
import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;
import com.mehtank.androminion.activities.GameActivity;
import com.mehtank.androminion.ui.CardView.CardState;
import com.mehtank.androminion.util.Achievements;
import com.mehtank.androminion.util.GameHistory;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.HapticFeedback;
import com.mehtank.androminion.util.HapticFeedback.AlertType;
import com.mehtank.androminion.util.Music;
import com.mehtank.androminion.util.PlayerAdapter;
import com.mehtank.androminion.util.PlayerSummary;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.api.Card;
import com.vdom.api.GameEvent.EventType;
import com.vdom.comms.Event;
import com.vdom.comms.Event.EventObject;
import com.vdom.comms.GameStatus;
import com.vdom.comms.MyCard;
import com.vdom.comms.SelectCardOptions;
import com.vdom.core.Cards;
import com.vdom.core.Game;
import com.vdom.core.IndirectPlayer;
import com.vdom.core.Type;
import com.vdom.comms.SelectCardOptions.PickType;

public class GameTable extends LinearLayout implements OnItemClickListener, OnItemLongClickListener {
    private static final String TAG = "GameTable";

    private final GameActivity top;

    private PlayerAdapter players = new PlayerAdapter(getContext());

    public PlayerAdapter getPlayerAdapter() {
        return players;
    }

    private CardRowView playedGV;
    CardGroup hand, played, archive, crypt, prince, inheritance, blackMarket;
    View archiveColumn, cryptColumn, princeColumn, inheritanceColumn, blackMarketColumn;
    private View mats;
    private MatTiles matTiles;
    TextView playedHeader;

    GridView moneyPileGV, vpPileGV, supplyPileGV, prizePileGV, nonSupplyPileGV, eventPileGV;
    CardGroup moneyPile, vpPile, supplyPile, prizePile, nonSupplyPile, eventPile;

    LinearLayout tr;
    private ScrollView boardScroll;
    private ViewGroup board;
    private View turnBar;
    private View logButton;
    /** Your deck and discard pile in the top bar, and their cards from the last status */
    private TextView deckButton, trashButton;
    private PileIcon deckIcon, trashIcon;
    private int[] myDeck = new int[0], myDiscard = new int[0], trashPile = new int[0];
    /** The viewer's hand, for the list behind the pile icon */
    private int[] myHandCards = new int[0];
    /** Your cards in play during your own turn, for the list of all your cards, see showDeckAndDiscard() */
    private int[] myPlayedCards = new int[0];
    /** The cards in play of the last status, to see which ones have just been played, see markPlayed() */
    private int[] lastPlayed = new int[0];
    /** The number of cards in the trash that the top bar shows, -1 before the first status; see setPiles() */
    private int trashShown = -1;
    /** The player whose deck and discard pile were shown last: another person's numbers are no reason for a pop */
    private int pilesOf = -1;
    /** The piles' numbers have been shown once since the start or Continue: from then on a lower one animates */
    private boolean countsShown;
    /** The empty supply piles and how many of them end the game, see getEndWarning() */
    private int[] emptyPiles = new int[0];
    /** All cards of the player who has the device */
    /** All cards of each player, see GameStatus.allCards */
    private int[][] allCards = new int[0][];
    /** The cards on each player's Island, Tavern and Exile mats, see GameStatus.islands */
    private int[][] islands = new int[0][], taverns = new int[0][], exiles = new int[0][];
    /** The cards on your own Native Village mat, which only you know */
    private int[] myVillage = new int[0];
    /** While the log is open, a button to close it takes the place of the buttons and the hand */
    private View closeLogBar;
    private boolean gameOverShown;
    /** An explanation of a counter in the top bar, see showCounterTip() */
    private PopupWindow tip;
    /** The card a person has just bought, see playSound() */
    private String boughtCard;
    /** The sound that a button has played already, see playSound() */
    private SoundEffects.Sound playedSound;
    /** The pile picked last, and when: a quick second tap on it buys it, see onCardClick() */
    private CardState doubleTapCard;
    private long doubleTapAt;
    private static final long DOUBLE_TAP_MS = 300; // as long as Android's own; with more, two single taps bought cards
    /** The counter of the last explanation, and when it closed: a second tap on that counter only closes it */
    private View tipCounter;
    private long tipClosedAt;
    private int pilesToEnd = 3;
    private int cardsInPlay;
    private String cardStyle;
    private CardNotice cardNotice;
    LinearLayout gameOver;
    ScrollView gameOverScroll;
    private View gameOverButtons;
    /** The players' names from the last status, see GameActivity.replay() */
    private String[] realNames;
    private final PlayerNames playerNames = new PlayerNames(getContext(), this::getPlayerNames);

    View supply;
    private View choice;
    View myCardView;
    private static int[] costs = {};
    
    TextView actionText;
    LinearLayout deckStatus;
    /**
     * Button that are pressed to confirm or decline an option
     */
    Button select, pass;
    private float selectTextSize;
    private TurnBanner turnBanner;
    /** For somebody's first game */
    private GuideTips guide;
    String indicator;
    private GameLogView gameLog;
    TextView latestTurn;
    SelectStringView sv;

    Achievements achievements;
    CardAnimator animator;
    /** Cards that glide to their new places, see showStatus() */
    private CardFlights flights;

    /** The players' boxes on the game-over screen, see selectFinal() */
    private final ArrayList<FinalView> finalViews = new ArrayList<FinalView>();
    private ScoreBoxes scoreBoxes;
    /** Everyone's points through the game, below the boxes, or null */
    private PointsGraphView pointsGraph;
    /** The turn that a finger holds on the graph, for the numbers on the board, or -1 */
    private int heldTurn = -1;
    
    long gameTime = 0;
    long lastTimeClockStarted = 0;
    boolean gameTimePaused = true;

    /**
     * Information about a selected card: group, position in that group, CardState
     */
    private class CardInfo {
        public CardState cs;
        public CardGroup parent;
        public int pos;

        public CardInfo(CardState cs, CardGroup parent, int pos) {
            this.cs = cs;
            this.parent = parent;
            this.pos = pos;
        }
    }
    /**
     * List of cards that were selected
     */
    ArrayList<CardInfo> openedCards = new ArrayList<CardInfo>();
    int maxOpened = 0;
    boolean exactOpened = true;
    int minOpened = 0;
    boolean myTurn;
    private int playersTurn;
    /** Whose turn began last, or -1 before the first turn */
    private int lastTurn = -1;
    /** From the start of a turn until its player draws the next hand */
    private boolean turnRuns;
    /** The numbers in the top bar during this turn, or null before the first ones, see setTurnInfo() */
    private String[] turnNumbers;
    /** The people who play on this device, the owner first */
    private List<String> people = new ArrayList<String>();
    /** The index of the player whose cards are shown */
    private int viewer = 0;

    boolean finalStatsReported = false;
    /** What the game is played with, for its history, see getKingdom() */
    private List<String> kingdom = new ArrayList<String>();
    private String preset;

    double textScale = GameTableViews.textScale;

    
    public void pauseGameTimer() {
    	if (!gameTimePaused) {
    		gameTime += System.currentTimeMillis() - lastTimeClockStarted;
    		gameTimePaused = true;
    	}
    }
    
    public long getPlayTime() {
        return gameTime;
    }

    public void setPlayTime(long gameTime) {
        this.gameTime = gameTime;
        lastTimeClockStarted = System.currentTimeMillis();
    }

    /** What the players have gained and trashed in the last turns, and the starts of those turns, while a game is being restored */
    private final ArrayList<OldLabel> oldLabels = new ArrayList<OldLabel>();
    private int oldTurns;

    /** The start of a player's turn if there is no card */
    private static class OldLabel {
        final int player;
        final MyCard card;
        final CardAnimator.ShowCardType type;

        OldLabel(int player, MyCard card, CardAnimator.ShowCardType type) {
            this.player = player;
            this.card = card;
            this.type = type;
        }
    }

    /** Keeps the turns that the labels of the players can still be from, see CardAnimator.newTurn(), also with extra turns */
    private void addOldTurn(int player) {
        oldLabels.add(new OldLabel(player, null, null));
        oldTurns++;
        while (oldTurns > 4 * players.getCount()) {
            do
                oldLabels.remove(0);
            while (oldLabels.get(0).card != null);
            oldTurns--;
        }
    }

    /**
     * Something that happened before the game was interrupted. Nothing is shown before finishRestoring(), because
     * that would take a long time.
     */
    private void addOldEvent(GameStatus gs, String s, Event event) {
        setPlayerName(gs);
        addToLog(gs, s, event);
        if (event.b) {
            myTurn = gs.whoseTurn == viewer;
            playersTurn = gs.whoseTurn;
            addOldTurn(gs.whoseTurn);
            lastTurn = gs.whoseTurn;
        }
    }

    /** In a network game there is no Replay: the others would have to join again */
    public void setReplayAllowed(boolean allowed) {
        findViewById(R.id.replayButton).setVisibility(allowed ? VISIBLE : GONE);
    }

    /** @param people the people who play on this device, the owner first */
    public void setPeople(List<String> people) {
        this.people = new ArrayList<String>(people);
        flights.beQuiet();
        viewer = Math.max(0, getLonePerson());
        myTurn = playersTurn == viewer;
    }

    /**
     * @return the player of the only person on this device, found by name: in a network game that need not be the
     *         first player. -1 with several people, or if the name isn't found (then it is the first player).
     */
    private int getLonePerson() {
        if (people.size() != 1)
            return -1;
        for (int i = 0; i < players.getCount(); i++) {
            if (people.get(0).equals(getPlayerName(i)))
                return i;
        }
        return -1;
    }

    /** Another person has the device. */
    public void setViewer(String name) {
        flights.beQuiet(); // nobody may see the last person's cards leave
        for (int i = 0; i < players.getCount(); i++) {
            if (name.equals(getPlayerName(i)))
                viewer = i;
        }
        myTurn = playersTurn == viewer;
        showWhoPlays();
    }

    private String getPlayerName(int player) {
        if (realNames != null && player < realNames.length)
            return realNames[player];
        return player < players.getCount() ? players.getItem(player).name : null;
    }

    private String[] getPlayerNames() {
        String[] names = new String[players.getCount()];
        for (int i = 0; i < names.length; i++)
            names[i] = getPlayerName(i);
        return names;
    }

    /** @return the names of the people on this device */
    private List<String> getPeople() {
        if (people.size() > 1 || players.getCount() == 0 || getLonePerson() >= 0)
            return people;
        return Collections.singletonList(players.getItem(0).name);
    }

    /** @return whether the player with this index plays on this device */
    private boolean isPerson(int player) {
        if (people.size() <= 1)
            return player == Math.max(0, getLonePerson());
        return people.contains(getPlayerName(player));
    }

    private void addToLog(GameStatus gs, String s, Event event) {
        if (s != null)
            gameLog.add(event, s, gs.name, gs.turnCounts[gs.whoseTurn], gs.isFleetRound && event.b, getPlayerColor(getResources(), gs.whoseTurn));
    }

    /** Shows everything from addOldEvent(). */
    public void finishRestoring() {
        countsShown = false; // the numbers of the continued game come next, all at once
        trashShown = -1;
        showWhoPlays();
        for (OldLabel old : oldLabels) {
            if (old.card == null)
                animator.newTurn(deckStatus, old.player, true);
            else
                animator.showCard(deckStatus.getChildAt(old.player), old.card, old.type, true);
        }
        oldLabels.clear();
        oldTurns = 0;
    }

    /** Players are added to the list when their first turn begins. */
    private void setPlayerName(GameStatus gs) {
        if (players.getCount() <= gs.whoseTurn) {
            for (int i = players.getCount(); i < gs.whoseTurn; i++)
                addPlayer("--");
            addPlayer(gs.name);
        } else {
            players.getItem(gs.whoseTurn).name = gs.name;
        }
    }

    /** The heading of the cards in play */
    private void showWhoPlays() {
        playedHeader.setText(myTurn || playersTurn >= players.getCount() ? top.getString(R.string.played_header)
                : players.getItem(playersTurn).name + ":");
    }

    public void resumeGameTimer() {
    	lastTimeClockStarted = System.currentTimeMillis();
    	gameTimePaused = false;
    }

    /**
     * Initialize the card groups at the top of the screen, where the card piles go
     */
    private void initTable() {
        moneyPile = new CardGroup(top, true); // the layout depends on the card style
        moneyPileGV = (GridView) findViewById(R.id.moneyPileGV);
        moneyPileGV.setAdapter(moneyPile);
        moneyPileGV.setOnItemClickListener(this);
        moneyPileGV.setOnItemLongClickListener(this);

        vpPile = new CardGroup(top, true);
        vpPileGV = (GridView) findViewById(R.id.vpPileGV);
        vpPileGV.setAdapter(vpPile);
        vpPileGV.setOnItemClickListener(this);
        vpPileGV.setOnItemLongClickListener(this);

        supplyPile = new CardGroup(top, true);
        supplyPileGV = (GridView) findViewById(R.id.supplyPileGV);
        supplyPileGV.setAdapter(supplyPile);
        supplyPileGV.setOnItemClickListener(this);
        supplyPileGV.setOnItemLongClickListener(this);

        nonSupplyPile = new CardGroup(top, true, new MyCard.CardNonSupplyComparator()).setLayout(CardGroup.Layout.COMPACT);
        nonSupplyPileGV = (GridView) findViewById(R.id.nonSupplyPileGV);
        nonSupplyPileGV.setAdapter(nonSupplyPile);
        nonSupplyPileGV.setOnItemClickListener(this);
        nonSupplyPileGV.setOnItemLongClickListener(this);

        prizePile = new CardGroup(top, true).setLayout(CardGroup.Layout.COMPACT);
        prizePileGV = (GridView) findViewById(R.id.prizePileGV);
        prizePileGV.setAdapter(prizePile);
        prizePileGV.setOnItemClickListener(this);
        prizePileGV.setOnItemLongClickListener(this);
        
        eventPile = new CardGroup(top, true, new MyCard.CardEventLandmarkComparator());
        eventPileGV = (GridView) findViewById(R.id.eventPileGV);
        eventPileGV.setAdapter(eventPile);
        eventPileGV.setOnItemClickListener(this);
        eventPileGV.setOnItemLongClickListener(this);
        for (GridView piles : new GridView[] { moneyPileGV, vpPileGV, supplyPileGV, nonSupplyPileGV, prizePileGV, eventPileGV })
            SoundEffects.noPhoneSound(piles); // see onCardClick()

        applyCardStyle();
    }

    /** Shows the board in the card style from the settings. It can be changed during a game. */
    public void applyCardStyle() {
        boolean small = CardView.hasSmallTiles(top);
        boolean pictures = CardView.hasPictures(top);
        cardStyle = CardView.getStyleWithOptions(top);

        supplyPile.setLayout(!small ? CardGroup.Layout.RULES : CardView.getSmallPileLayout(top, false));
        eventPile.setLayout(!small ? CardGroup.Layout.RULES : CardView.getSmallPileLayout(top, true));
        for (CardGroup piles : new CardGroup[] { nonSupplyPile, prizePile })
            piles.setLayout(!small ? CardGroup.Layout.COMPACT : CardView.getSmallPileLayout(top, false));
        for (CardGroup piles : new CardGroup[] { moneyPile, vpPile })
            piles.setLayout(pictures ? CardGroup.Layout.PICTURE_WIDE : CardGroup.Layout.COMPACT);

        for (GridView grid : new GridView[] { supplyPileGV, eventPileGV })
            ((BoardGridView) grid).setColumns(small ? R.integer.columns_squares : R.integer.columns_kingdom);
        for (GridView grid : new GridView[] { nonSupplyPileGV, prizePileGV })
            ((BoardGridView) grid).setColumns(small ? R.integer.columns_squares : R.integer.columns_cards);
        for (GridView grid : new GridView[] { moneyPileGV, vpPileGV, supplyPileGV, eventPileGV, nonSupplyPileGV, prizePileGV })
            ((BoardGridView) grid).recreateTiles();
        if (board != null)
            arrangeExtraPiles();

        if (hand != null) { // not yet while the table is built
            hand.setLayout(getHandLayout());
            played.setLayout(getHandLayout());
            for (int id : new int[] { R.id.handGV, R.id.playedGV })
                ((CardRowView) findViewById(id)).recreateTiles();
            matTiles.recreateTiles();
        }
    }

    private CardGroup.Layout getHandLayout() {
        return CardView.hasPictures(top) ? CardGroup.Layout.HAND_PICTURE : CardGroup.Layout.HAND;
    }

    /** @return whether the card style in the settings, or one of its options, is another one than on the board */
    public boolean isCardStyleOutdated() {
        return !CardView.getStyleWithOptions(top).equals(cardStyle);
    }

    /**
     * Initialize card groups that belong to the user (hand, played, archive, prince). The mats for many cards, such as
     * Island and Tavern, are single tiles, see MatTiles
     */
    private void initHand() {
        hand = newCardRow(R.id.handGV, getHandLayout(), true);
        ((CardRowView) findViewById(R.id.handGV)).keepHeight();
        played = newCardRow(R.id.playedGV, getHandLayout(), true);
        playedGV = (CardRowView) findViewById(R.id.playedGV);
        playedGV.setFollowNewest(true); // the card just played stays in sight

        archive = newCardRow(R.id.archiveGV, CardGroup.Layout.MAT, false);
        archiveColumn = findViewById(R.id.archiveColumn);
        crypt = newCardRow(R.id.cryptGV, CardGroup.Layout.MAT, false);
        cryptColumn = findViewById(R.id.cryptColumn);
        prince = newCardRow(R.id.princeGV, CardGroup.Layout.MAT, false);
        princeColumn = findViewById(R.id.princeColumn);
        inheritance = newCardRow(R.id.inheritanceGV, CardGroup.Layout.MAT, false);
        inheritanceColumn = findViewById(R.id.inheritanceColumn);
        blackMarket = newCardRow(R.id.blackMarketGV, CardGroup.Layout.MAT, false);
        blackMarketColumn = findViewById(R.id.blackMarketColumn);

        mats = findViewById(R.id.mats);
        matTiles = (MatTiles) findViewById(R.id.matTiles);

        playedHeader = (TextView) findViewById(R.id.playedHeader);

        //only for help
        myCardView = findViewById(R.id.myCardView);
    }

    private CardGroup newCardRow(int id, CardGroup.Layout layout, boolean selectable) {
        CardGroup cards = new CardGroup(top, false).setLayout(layout);
        ((CardRowView) findViewById(id)).setCards(cards, selectable ? this::onCardClick : null);
        return cards;
    }

    /**
     * Initialize player information list (right of the screen)
     */
    private void initTurnPanel() {
        choice = findViewById(R.id.choice);

        select = (Button) findViewById(R.id.select);
        selectTextSize = select.getTextSize();
        turnBanner = (TurnBanner) findViewById(R.id.turnBanner);
        setSelectText(SelectCardOptions.PickType.SELECT);
        select.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cardSelected((Button) v); }
        });

        pass = (Button) findViewById(R.id.pass);
        pass.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cardSelected((Button) v); }
        });

        deckStatus = (LinearLayout) findViewById(R.id.deckStatus);
        players.setContainer(deckStatus);
        deckStatus.setEnabled(true);

        actionText = (TextView) findViewById(R.id.actionText);
        finalViews.clear();
    }

    public GameTable(Context context) {
        this(context, null);
    }

    public GameTable(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public GameTable(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs); //TODO remove this workaround
        //super(context, attrs, defStyle); // fails with exception...
        this.top = (GameActivity) context;

        setOrientation(VERTICAL);

        animator = new CardAnimator();

        try {
            achievements = new Achievements(top, top::showAchievement);
        }
        catch(Exception e) {
            e.printStackTrace();
        }

        LayoutInflater.from(context).inflate(R.layout.view_gametable, this, true);

        supply = findViewById(R.id.supply);
        initTable();
        tr = (LinearLayout) findViewById(R.id.tr);
        // Over the hand and its buttons, a swipe from the edge of the screen isn't Android's gesture for Back: whoever
        // scrolls the hand would leave the game with the second one. Android allows this for 200dp.
        tr.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                ViewCompat.setSystemGestureExclusionRects(v, Collections.singletonList(new Rect(0, 0, right - left, bottom - top))));
        boardScroll = (ScrollView) findViewById(R.id.boardScroll);
        board = (ViewGroup) findViewById(R.id.board);
        board.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft)
                board.post(this::arrangeExtraPiles);
        });
        turnBar = findViewById(R.id.turnBar);
        logButton = findViewById(R.id.logButton);
        logButton.setOnClickListener(v -> logToggle());
        turnBar.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (left != oldLeft || right != oldRight || bottom - top != oldBottom - oldTop)
                v.post(this.top::placeTopBar);
        });
        deckButton = (TextView) findViewById(R.id.myDeck);
        deckButton.setOnClickListener(v -> showDeckAndDiscard());
        deckIcon = new PileIcon(deckButton);
        trashButton = (TextView) findViewById(R.id.trashPile);
        trashIcon = new PileIcon(trashButton);
        trashButton.setOnClickListener(v -> new PileDialog(top, getContext().getString(R.string.pile_trash, trashPile.length), trashPile).show());
        // A tap on a player's row shows all of their cards; your own, as the pile icon does
        players.setOnRowClickListener(player -> {
            if (player >= allCards.length || allCards[player] == null || allCards[player].length == 0)
                return;
            if (player == viewer) {
                showDeckAndDiscard();
                return;
            }
            // Another player's cards, and below them those on their mats, which everyone may see
            int[] cards = allCards[player];
            List<PileDialog.Section> sections = new ArrayList<PileDialog.Section>();
            sections.add(new PileDialog.Section(getContext().getString(R.string.pile_player, players.getItem(player).name, cards.length), cards));
            for (PileDialog.Section mat : getMats(player)) {
                if (mat.cards.length > 0)
                    sections.add(mat);
            }
            new PileDialog(top, sections).show();
        });
        for (int id : new int[] { R.id.turnActions, R.id.turnBuys, R.id.turnCoins, R.id.turnPotions })
            SoundEffects.setOnClickListener(turnBar.findViewById(id), this::showCounterTip);
        initHand();
        initTurnPanel();
        gameOver = (LinearLayout) findViewById(R.id.gameOver);
        gameOverScroll = (ScrollView) findViewById(R.id.gameOverScroll);
        gameOverButtons = findViewById(R.id.gameOverButtons);
        findViewById(R.id.replayButton).setOnClickListener(v -> top.replay());
        findViewById(R.id.mainMenuButton).setOnClickListener(v -> top.goToMainMenu());
        gameLog = (GameLogView) findViewById(R.id.gameLog);
        gameLog.setPlayerNames(playerNames);
        closeLogBar = findViewById(R.id.closeLogBar);
        findViewById(R.id.closeLogButton).setOnClickListener(v -> closeLog());
        cardNotice = (CardNotice) findViewById(R.id.cardNotice);
        cardNotice.setPlayerNames(playerNames);
        flights = new CardFlights(top, this, (CardRowView) findViewById(R.id.handGV), playedGV, deckIcon, trashIcon, deckStatus,
                new GridView[] { moneyPileGV, vpPileGV, supplyPileGV, prizePileGV, nonSupplyPileGV, eventPileGV });

        guide = new GuideTips(top, new GuideTips.Table() {
            @Override
            public View getPlace(GuideTips.Tip tip) {
                switch (tip) {
                case TURN:
                    return turnBar.findViewById(R.id.turnActions);
                case TREASURES:
                    return select;
                case HOLD:
                    return supplyPileGV;
                case BUY:
                    return supply;
                case DISCARD:
                    return deckButton;
                case PLAYERS:
                    return deckStatus;
                case END:
                    return vpPileGV;
                default: // Hand and Actions
                    return findViewById(R.id.handGV);
                }
            }

            @Override
            public List<List<View>> getTargets(GuideTips.Tip tip) {
                return getTipTargets(tip);
            }

            @Override
            public View getBottomPanel() {
                return tr;
            }

            @Override
            public boolean hasDiscarded() {
                return myDiscard.length > 0;
            }

            @Override
            public int getTurn() {
                return viewer < players.getCount() ? players.getItem(viewer).turns : 0;
            }
        });

        arrangeForWidth();
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        arrangeForWidth();
        post(this::arrangeExtraPiles); // the piles have reset their columns, even if the board is as wide as before
    }

    /** On a wide screen, the buttons are next to the hand. That leaves more room for the board. */
    private void arrangeForWidth() {
        boolean wide = getResources().getConfiguration().screenWidthDp >= 600;
        float density = getResources().getDisplayMetrics().density;
        tr.setOrientation(wide ? HORIZONTAL : VERTICAL);
        tr.removeView(choice);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(wide ? (int) (340 * density) : LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM;
        lp.leftMargin = wide ? (int) (16 * density) : 0;
        tr.addView(choice, wide ? 1 : 0, lp);

        lp = (LinearLayout.LayoutParams) myCardView.getLayoutParams();
        lp.width = wide ? 0 : LayoutParams.MATCH_PARENT;
        lp.weight = wide ? 1 : 0;
        myCardView.setLayoutParams(lp);
    }

    /**
     * Removes the top bar from the table, so that it can be put into the app bar.
     * @param textColor colour of the text in the app bar
     */
    public View takeTurnBar(int textColor) {
        ((ViewGroup) turnBar.getParent()).removeView(turnBar);
        turnBar.setPadding(0, 0, 0, 0);
        turnBar.setBackground(null);
        ((TextView) turnBar.findViewById(R.id.turnTitle)).setTextColor(textColor);
        ((ImageView) logButton).setColorFilter(textColor);
        return turnBar;
    }

    /** @return whether it is the turn of the person whose cards are on the screen */
    public boolean isViewersTurn() {
        return myTurn;
    }

    public boolean hasCardsInHand() {
        return hand.getCount() > 0;
    }

    /** @return where the top bar ends, from the top edge of the screen */
    int getTopBarBottom() {
        int[] place = new int[2];
        turnBar.getLocationInWindow(place);
        return place[1] + turnBar.getHeight();
    }

    /** The width of a number in the top bar, see the style TurnNumber */
    private static final int NUMBER_DP = 36;
    /** The narrow space between the numbers of the top bar, for a camera next to them */
    private static final int TIGHT_DP = 4;

    /**
     * The numbers of the top bar are on its left side and the icons on its right side. Moves the numbers together if
     * that helps.
     * @param camera the part of the screen that the camera takes up
     * @return whether the camera is in between, whatever happens in this game
     */
    public boolean leavesRoomFor(Rect camera) {
        if (turnBar.getHeight() == 0 || camera.bottom > turnBar.getHeight())
            return false;
        int[] place = new int[2];
        logButton.getLocationInWindow(place);
        // The deck and the trash are left of the log, but not before the game has begun
        int icons = place[0] - ((LinearLayout.LayoutParams) logButton.getLayoutParams()).leftMargin;
        for (View icon : new View[] { deckButton, trashButton }) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) icon.getLayoutParams();
            icons -= lp.leftMargin + lp.width + lp.rightMargin;
        }
        icons += ((LinearLayout.LayoutParams) deckButton.getLayoutParams()).leftMargin; // the camera can be there
        turnBar.getLocationInWindow(place);
        boolean potions = false;
        for (MyCard card : GameTableViews.cardsInPlay)
            potions |= card.originalSafeName.equals(Cards.potion.getSafeName());
        int count = potions ? 4 : 3;
        float density = getResources().getDisplayMetrics().density;
        int normal = getResources().getDimensionPixelSize(R.dimen.margin_supply), tight = Math.round(TIGHT_DP * density);
        int number = Math.round(NUMBER_DP * density), space = camera.left - place[0] - count * number;
        boolean isTight = space < (count - 1) * normal && space >= (count - 1) * tight;
        for (int id : new int[] { R.id.turnActions, R.id.turnBuys, R.id.turnCoins }) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) turnBar.findViewById(id).getLayoutParams();
            if (lp.rightMargin != (isTight ? tight : normal)) {
                lp.rightMargin = isTight ? tight : normal;
                turnBar.requestLayout();
            }
        }
        return space >= (count - 1) * tight && camera.right <= icons;
    }

    /** @return what a tip of the first game mentions, see TipView.Targets */
    private List<List<View>> getTipTargets(GuideTips.Tip tip) {
        List<View> first = new ArrayList<View>(), second = new ArrayList<View>();
        switch (tip) {
        case TURN:
            first.add(turnBar.findViewById(R.id.turnActions));
            second.add(turnBar.findViewById(R.id.turnBuys));
            break;
        case TREASURES:
            first.add(select);
            second.add(turnBar.findViewById(R.id.turnCoins));
            break;
        case HOLD: // one in the middle of the last row, next to the tip
            int count = supplyPileGV.getChildCount(), columns = Math.max(1, supplyPileGV.getNumColumns());
            if (count > 0)
                first.add(supplyPileGV.getChildAt(Math.min(count - 1, (count - 1) / columns * columns + columns / 2)));
            break;
        case BUY:
            for (GridView grid : new GridView[] { moneyPileGV, supplyPileGV, vpPileGV }) {
                for (int i = 0; i < grid.getChildCount(); i++) {
                    CardView tile = (CardView) grid.getChildAt(i);
                    if (tile.getState() == null || tile.getState().choice != CardView.Choice.ALLOWED || !tile.getCostView().isShown())
                        continue;
                    boolean isSilver = tile.getCard().originalSafeName.equals(Cards.silver.getSafeName()); // the tip recommends it
                    first.add(isSilver ? 0 : first.size(), tile.getCostView());
                    second.add(isSilver ? 0 : second.size(), tile.getCountView());
                }
            }
            break;
        case DISCARD:
            first.add(deckButton);
            break;
        case PLAYERS: // the last row is next to the tip
            for (int i = deckStatus.getChildCount() - 1; i >= 0; i--) {
                View row = deckStatus.getChildAt(i);
                first.add(row.findViewById(R.id.countsVp));
                second.add(row.findViewById(R.id.countsHand));
                second.add(row.findViewById(R.id.countsCards));
            }
            break;
        case ACTIONS:
            for (CardView tile : ((CardRowView) findViewById(R.id.handGV)).getTiles()) {
                if (tile.getState().choice == CardView.Choice.ALLOWED)
                    first.add(tile);
            }
            second.add(turnBar.findViewById(R.id.turnActions));
            break;
        case END:
            for (int i = 0; i < vpPileGV.getChildCount(); i++) {
                CardView tile = (CardView) vpPileGV.getChildAt(i);
                if (tile.getCard().originalSafeName.equals(Cards.province.getSafeName())) {
                    first.add(tile);
                    second.add(tile.getCountView());
                }
            }
            break;
        default: // the frame is enough for the hand
        }
        List<List<View>> targets = new ArrayList<List<View>>();
        for (List<View> views : Arrays.asList(first, second)) {
            for (int i = views.size() - 1; i >= 0; i--) {
                if (views.get(i) == null || !views.get(i).isShown())
                    views.remove(i);
            }
            if (!views.isEmpty())
                targets.add(views);
        }
        return targets;
    }

    /**
     * Turn log view on or off
     */
    public void logToggle() {
        boolean open = gameLog.getVisibility() != VISIBLE;
        flights.stop();
        gameLog.setVisibility(open ? VISIBLE : GONE);
        logButton.setActivated(open);
        SoundEffects.setGoesBack(logButton, open);
        if (open) {
            guide.hide();
            gameLog.showLatest();
        }
        showBottomBar();
        top.hideQuestionPanels(open);
    }

    public boolean isLogOpen() {
        return gameLog.getVisibility() == VISIBLE;
    }

    /** Shows the buttons and the hand, or after the game its buttons. While the log is open, only a button that closes it. */
    private void showBottomBar() {
        boolean logOpen = gameLog.getVisibility() == VISIBLE;
        closeLogBar.setVisibility(logOpen ? VISIBLE : GONE);
        tr.setVisibility(!logOpen && !gameOverShown ? VISIBLE : GONE);
        gameOverButtons.setVisibility(!logOpen && gameOverShown ? VISIBLE : GONE);
    }

    /** A short explanation below a counter of the top bar. It closes by itself, or with a tap anywhere. */
    private void showCounterTip(View counter) {
        // A tap on the counter first closes its explanation as a tap outside it, so don't open it again right away
        if (tip != null && tip.isShowing() || counter == tipCounter && SystemClock.uptimeMillis() - tipClosedAt < 400) {
            boolean same = counter == tipCounter;
            if (tip != null)
                tip.dismiss();
            if (same)
                return;
        }
        Context context = getContext();
        String text;
        if (counter.getId() == R.id.turnActions)
            text = context.getString(R.string.tip_actions);
        else if (counter.getId() == R.id.turnBuys)
            text = context.getString(R.string.tip_buys);
        else if (counter.getId() == R.id.turnPotions)
            text = context.getString(R.string.tip_potion);
        else
            text = context.getString(R.string.tip_coins);
        TextView view = (TextView) LayoutInflater.from(context).inflate(R.layout.view_tip, null);
        view.setText(text);
        final PopupWindow shown = new PopupWindow(view, LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        shown.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); // so that a tap outside closes it
        shown.setOutsideTouchable(true);
        shown.setElevation(6 * getResources().getDisplayMetrics().density);
        shown.setOnDismissListener(() -> tipClosedAt = SystemClock.uptimeMillis());
        view.setOnClickListener(v -> shown.dismiss()); // a tap on the text closes it
        SoundEffects.setGoesBack(view, true);
        shown.showAsDropDown(counter, 0, (int) (4 * getResources().getDisplayMetrics().density));
        view.postDelayed(shown::dismiss, 3500);
        tip = shown;
        tipCounter = counter;
    }

    /** @return the names of all players in the game, or null before the first status */
    public String[] getRealNames() {
        return realNames;
    }

    /** @return false if the log wasn't open */
    public boolean closeLog() {
        if (gameLog.getVisibility() != VISIBLE)
            return false;
        logToggle();
        return true;
    }

    /**
     * A new game was stared, we are given the information about the game setup
     * @param cards Cards that are in play
     * @param players Names of players
     * @param preset see NewGame
     */
    public void newGame(MyCard[] cards, String[] players, List<Card> druidBoons, Card wayOfTheMouseCard, String preset) {
        this.preset = preset;
        guide.hide();
        GameTableViews.clearCards();
        openedCards.clear();
        moneyPile.clear();
        vpPile.clear();
        supplyPile.clear();
        prizePile.clear();
        eventPile.clear();
        nonSupplyPile.clear();
        hand.clear();
        played.clear();
        archive.clear();
        crypt.clear();
        prince.clear();
        matTiles.clear();
        trashPile = new int[0];
        myHandCards = new int[0];
        myPlayedCards = new int[0];
        lastPlayed = new int[0];
        countsShown = false;
        trashShown = -1;
        lastTurn = -1;
        turnRuns = false;
        setMarkEmpty(true);
        emptyPiles = new int[0];
        allCards = new int[0][];
        islands = new int[0][];
        taverns = new int[0][];
        exiles = new int[0][];
        myVillage = new int[0];
        blackMarket.clear();
        inheritance.clear();
        // The rows are used again, so the cards gained in the last game have to go first
        for (int i = 0; i < deckStatus.getChildCount(); i++)
            animator.clear(deckStatus.getChildAt(i));
        oldLabels.clear();
        oldTurns = 0;
        flights.beQuiet();
        deckIcon.reset();
        trashIcon.reset();
        this.players.clear();

        showRequest("");
        gameLog.clear();
        cardNotice.clear();
        closeLog();
        gameOver.setVisibility(GONE);
        gameOver.removeAllViews(); // FIX: After playing two games in a row, winners of both games are displayed without this fix.
        finalViews.clear();
        setGains(null);
        heldTurn = -1;
        pointsGraph = null;
        gameOverScroll.setVisibility(GONE);
        gameOverShown = false;
        mats.setVisibility(VISIBLE);
        setSqueeze(0);
        showBottomBar();
        deckStatus.setVisibility(VISIBLE);
        finalStatsReported = false;

        for (MyCard c : cards)
            addCardToTable(c);
        kingdom = getKingdom(cards);
        showValues();
        GameTableViews.setDruidBoons(druidBoons);
        GameTableViews.setWayOfTheMouseCard(wayOfTheMouseCard);
        for (String s : players)
            addPlayer(s);
        vpPile.setPlayers(getPlayerAdapter());
        supplyPile.setPlayers(getPlayerAdapter());
        eventPile.setPlayers(getPlayerAdapter());

        // One row for the basic Treasures and one for the basic Victory cards
        moneyPileGV.setNumColumns(Math.max(3, moneyPile.getCount()));
        vpPileGV.setNumColumns(Math.max(4, vpPile.getCount()));
        setVisibleIfUsed(eventPileGV, eventPile);
        setVisibleIfUsed(nonSupplyPileGV, nonSupplyPile);
        setVisibleIfUsed(prizePileGV, prizePile);
        arrangeExtraPiles();

        top.placeTopBar(); // which now knows whether there are Potions
        // done setting up, remove splash screen
        top.nosplash();
        gameTime = 0;
        lastTimeClockStarted = System.currentTimeMillis();
        gameTimePaused = false;
    }

    /**
     * Events, piles outside the supply and prizes are often only one or two tiles each. If the tiles are small,
     * they share a row if they fit.
     */
    private void arrangeExtraPiles() {
        int columns = getResources().getInteger(R.integer.columns_squares);
        boolean oneRow = CardView.hasSmallTiles(top) && board.getWidth() > 0
                && eventPile.getCount() + nonSupplyPile.getCount() + prizePile.getCount() <= columns;
        int gap = getResources().getDimensionPixelSize(R.dimen.margin_cards);
        int tile = (board.getWidth() - board.getPaddingLeft() - board.getPaddingRight() - (columns - 1) * gap) / columns;

        ((LinearLayout) findViewById(R.id.extraPiles)).setOrientation(oneRow ? HORIZONTAL : VERTICAL);
        for (GridView grid : new GridView[] { eventPileGV, nonSupplyPileGV, prizePileGV }) {
            int count = ((CardGroup) grid.getAdapter()).getCount();
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) grid.getLayoutParams();
            lp.width = oneRow ? Math.max(1, count) * (tile + gap) - gap : LayoutParams.MATCH_PARENT;
            lp.rightMargin = oneRow ? gap : 0;
            grid.setLayoutParams(lp);
            if (oneRow)
                grid.setNumColumns(Math.max(1, count));
            else
                ((BoardGridView) grid).resetColumns();
        }
    }

    private static void setVisibleIfUsed(View view, CardGroup cards) {
        view.setVisibility(cards.getCount() > 0 ? VISIBLE : GONE);
    }

    /** Pads the title so that its text is in the middle of the screen: as much on one side as the other side takes */
    private final View.OnLayoutChangeListener centerTitle = (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
        int[] place = new int[2];
        v.getLocationOnScreen(place);
        int screen = v.getRootView().getWidth();
        int before = place[0], after = screen - place[0] - v.getWidth();
        int padLeft = Math.max(0, after - before), padRight = Math.max(0, before - after);
        if (v.getPaddingLeft() != padLeft || v.getPaddingRight() != padRight)
            v.post(() -> v.setPadding(padLeft, 0, padRight, 0));
    };

    /** Shows a text in the top bar instead of what is left of the turn. */
    private void showTitle(String title) {
        final TextView titleView = (TextView) turnBar.findViewById(R.id.turnTitle);
        titleView.setText(title);
        titleView.removeOnLayoutChangeListener(centerTitle);
        if (top.isCameraInTopBar()) {
            titleView.setGravity(Gravity.START | Gravity.CENTER_VERTICAL); // the camera is in the middle
            titleView.setPadding(0, 0, 0, 0);
        } else {
            // In the middle of the screen, not of the space left of the log button and the menu: see centerTitle
            titleView.setGravity(Gravity.CENTER);
            titleView.addOnLayoutChangeListener(centerTitle);
        }
        titleView.requestLayout();
        for (int id : new int[] { R.id.turnActions, R.id.turnBuys, R.id.turnCoins, R.id.turnPotions, R.id.myDeck, R.id.trashPile })
            turnBar.findViewById(id).setVisibility(GONE);
        findViewById(R.id.turnEffects).setVisibility(GONE);
    }

    /**
     * Shows how many cards you have, see showDeckTotal(), and the trash. An empty one is greyed out and can't be
     * opened. Both icons move when a card goes in, see PileIcon, the trash also when one comes out, and your cards pop a
     * little when you draw or discard some; but not with the first numbers of a game.
     */
    private void setPiles(int[] deck, int[] discard, int[] trash) {
        boolean moved = deck.length != myDeck.length || discard.length != myDiscard.length;
        if (countsShown && pilesOf == viewer && !flights.bringsGain(viewer)) {
            if (flights.hasGained(viewer))
                deckIcon.bump();
            else if (moved)
                deckIcon.pop();
        }
        pilesOf = viewer;
        myDeck = deck;
        myDiscard = discard;
        trashPile = trash;
        showDeckTotal();
        showPile(trashButton, trash.length, R.string.pile_trash);
        if (countsShown && trashShown >= 0 && trash.length != trashShown && !flights.bringsTrash())
            trashIcon.bump();
        trashShown = trash.length;
    }

    /** The pile icon shows all your cards, wherever they are, as the list it opens; see showDeckAndDiscard() */
    private void showDeckTotal() {
        int[] all = viewer >= 0 && viewer < allCards.length ? allCards[viewer] : null;
        int total = all != null && all.length > 0 ? all.length : myDeck.length + myDiscard.length + myHandCards.length;
        showPile(deckButton, total, R.string.pile_all_description);
    }

    /** For the numbers of a turn, which change often */
    private static final float SMALL_POP_SCALE = 1.14f;

    /** @return the cards that the counts still had, which are taken out of them */
    private static int[] take(Map<Integer, Integer> counts, int[] cards) {
        List<Integer> taken = new ArrayList<Integer>();
        for (int card : cards) {
            Integer count = counts.get(card);
            if (count == null || count == 0)
                continue;
            if (count == 1)
                counts.remove(card);
            else
                counts.put(card, count - 1);
            taken.add(card);
        }
        int[] result = new int[taken.size()];
        for (int i = 0; i < result.length; i++)
            result[i] = taken.get(i);
        return result;
    }

    /** @return the cards on this player's mat, from those of all players */
    private static int[] getMat(int[][] mats, int player) {
        return player < mats.length && mats[player] != null ? mats[player] : new int[0];
    }

    /** @return the cards on this player's Island, Tavern and Exile mats, each with a heading, also the empty ones */
    private List<PileDialog.Section> getMats(int player) {
        List<PileDialog.Section> mats = new ArrayList<PileDialog.Section>();
        int[] island = getMat(islands, player), tavern = getMat(taverns, player), exile = getMat(exiles, player);
        mats.add(new PileDialog.Section(getContext().getString(R.string.pile_island, island.length), island));
        mats.add(new PileDialog.Section(getContext().getString(R.string.mat_tavern) + " (" + tavern.length + ")", tavern));
        mats.add(new PileDialog.Section(getContext().getString(R.string.mat_exile) + " (" + exile.length + ")", exile));
        return mats;
    }

    /**
     * All your cards under a framed title; a tap on it splits them into your deck, your discard pile, your hand, your
     * mats, your cards in play and those set aside elsewhere, leaving out the empty ones, see
     * PileDialog.splittable(). The last two are what is left of all your cards, so that the parts add up to them.
     */
    private void showDeckAndDiscard() {
        Context context = getContext();
        int[] all = viewer < allCards.length ? allCards[viewer] : null;
        List<PileDialog.Section> parts = new ArrayList<PileDialog.Section>();
        parts.add(new PileDialog.Section(context.getString(R.string.pile_deck, myDeck.length), myDeck));
        parts.add(new PileDialog.Section(context.getString(R.string.pile_discard, myDiscard.length), myDiscard));
        parts.add(new PileDialog.Section(context.getString(R.string.pile_hand, myHandCards.length), myHandCards));
        parts.add(new PileDialog.Section(Strings.getCardName(Cards.nativeVillage) + " (" + myVillage.length + ")", myVillage));
        parts.addAll(getMats(viewer));
        if (all != null) {
            Map<Integer, Integer> rest = CardTiles.count(all);
            for (PileDialog.Section part : parts)
                take(rest, part.cards);
            int[] inPlay = take(rest, myPlayedCards);
            List<Integer> aside = new ArrayList<Integer>();
            for (Map.Entry<Integer, Integer> entry : rest.entrySet()) {
                for (int i = 0; i < entry.getValue(); i++)
                    aside.add(entry.getKey());
            }
            int[] setAside = new int[aside.size()];
            for (int i = 0; i < setAside.length; i++)
                setAside[i] = aside.get(i);
            parts.add(new PileDialog.Section(context.getString(R.string.pile_played, inPlay.length), inPlay));
            parts.add(new PileDialog.Section(context.getString(R.string.pile_set_aside, setAside.length), setAside));
        }
        if (all == null || all.length == 0) {
            List<PileDialog.Section> shown = new ArrayList<PileDialog.Section>();
            for (PileDialog.Section part : parts) {
                if (part.cards.length > 0)
                    shown.add(part);
            }
            if (!shown.isEmpty())
                new PileDialog(top, shown).show();
            return;
        }
        PileDialog.splittable(top, context.getString(R.string.pile_all, all.length), all, parts, getTopBarBottom()).show();
    }

    private static final float PILE_TEXT_DP = 15;

    private void showPile(TextView button, int count, int description) {
        SoundEffects.noPhoneSound(button);
        button.setVisibility(VISIBLE);
        button.setText(String.valueOf(count));
        DeckView.setPileNumberSize(button, PILE_TEXT_DP);
        button.setAlpha(count == 0 ? 0.35f : 1);
        button.setEnabled(count > 0);
        button.setContentDescription(getContext().getString(description, count));
    }

    /**
     * Shows what the current player has left this turn. A number that changes during the turn pops.
     * @param actions the number of actions
     * @param actionsText the same in words, for the screen reader
     */
    public void setTurnInfo(int actions, String actionsText, int buys, String buysText, String coins, int potions, String effects) {
        ((TextView) turnBar.findViewById(R.id.turnTitle)).setText("");
        TextView actionsView = (TextView) turnBar.findViewById(R.id.turnActions);
        setTextOrHide(actionsView, "" + actions);
        actionsView.setContentDescription(actionsText);
        TextView buysView = (TextView) turnBar.findViewById(R.id.turnBuys);
        setTextOrHide(buysView, "" + buys);
        buysView.setContentDescription(buysText);
        TextView coinsView = (TextView) turnBar.findViewById(R.id.turnCoins);
        setTextOrHide(coinsView, coins);
        // The flask only when there are potions to spend this turn
        TextView potionsView = (TextView) turnBar.findViewById(R.id.turnPotions);
        setTextOrHide(potionsView, potions > 0 ? String.valueOf(potions) : "");
        potionsView.setContentDescription(getContext().getString(R.string.potions_description, potions));
        TextView[] views = { actionsView, buysView, coinsView, potionsView };
        String[] numbers = { "" + actions, "" + buys, coins, "" + potions };
        for (int i = 0; turnRuns && turnNumbers != null && i < views.length; i++) {
            if (!numbers[i].equals(turnNumbers[i]))
                PileIcon.pop(views[i], SMALL_POP_SCALE);
        }
        turnNumbers = numbers;
        String warning = getEndWarning();
        setTextOrHide((TextView) findViewById(R.id.turnEffects), effects.isEmpty() || warning.isEmpty() ? effects + warning : effects + "\n" + warning);
    }

    /** Provinces or Colonies that are left with this many cards, or fewer, bring the end of the game near */
    private static final int FEW_LEFT = 3;

    /**
     * @return why the game can end soon, e.g. "3 Provinces left · 2/3 piles empty", or "": when few Provinces or
     *         Colonies are left, or one more empty pile would end it
     */
    private String getEndWarning() {
        ArrayList<String> reasons = new ArrayList<String>();
        for (MyCard card : GameTableViews.cardsInPlay) {
            boolean province = card.originalSafeName.equals(Cards.province.getSafeName());
            if (!province && !card.originalSafeName.equals(Cards.colony.getSafeName()))
                continue;
            int left = lastSupplySizes != null && card.id < lastSupplySizes.length ? lastSupplySizes[card.id] : FEW_LEFT + 1;
            if (left > 0 && left <= FEW_LEFT)
                reasons.add(getResources().getQuantityString(province ? R.plurals.end_provinces : R.plurals.end_colonies, left, left));
        }
        if (emptyPiles.length > 0 && emptyPiles.length >= pilesToEnd - 1)
            reasons.add(top.getString(R.string.end_piles, emptyPiles.length, pilesToEnd));
        return TextUtils.join(" \u00b7 ", reasons);
    }

    private static void setTextOrHide(TextView view, String text) {
        view.setText(text);
        view.setVisibility(text.isEmpty() ? GONE : VISIBLE);
    }

    /**
     * Tells the row of the cards in play which of them have just been played: those after the ones it had before, if
     * they are still the same. A card that stays in play from an earlier turn, such as a Duration, comes with a
     * negative number and isn't new.
     */
    private void markPlayed(int[] now) {
        int same = 0;
        while (same < lastPlayed.length && same < now.length && Math.abs(lastPlayed[same]) == Math.abs(now[same]))
            same++;
        if (same < lastPlayed.length)
            playedGV.clearNew(); // a new turn, or a card has left play
        int first = same;
        while (first < now.length && now[first] < 0)
            first++;
        if (first < now.length)
            playedGV.markNew(first);
        lastPlayed = now.clone();
    }

    /** Scrolls the board to the cards in play when one was added out of sight, and back when a new turn starts. */
    private void showPlayedCards() {
        boolean added = played.getCount() > cardsInPlay;
        cardsInPlay = played.getCount();
        if (cardsInPlay == 0) {
            boardScroll.smoothScrollTo(0, 0);
        } else if (added) {
            // Wait until the new card has been laid out
            boardScroll.post(() -> {
                int hidden = playedGV.getBottom() + board.getPaddingBottom() - boardScroll.getHeight() - boardScroll.getScrollY();
                if (hidden > 0)
                    boardScroll.smoothScrollBy(0, hidden);
            });
        }
    }

    /** Marks every card on the screen as allowed or not allowed for the current choice. */
    private void updateChoices() {
        for (CardGroup group : new CardGroup[] { moneyPile, vpPile, supplyPile, eventPile, nonSupplyPile, prizePile, hand, played }) {
            // Cards in play are only dimmed when the choice is about them
            boolean nothingToChoose = sco == null || (group == played && !sco.fromPlayed);
            for (int i = 0; i < group.getCount(); i++) {
                CardState cs = (CardState) group.getItem(i);
                cs.choice = nothingToChoose ? CardView.Choice.NONE
                        : isAcceptable(cs, group) ? CardView.Choice.ALLOWED
                        : isGainable(cs, group) ? CardView.Choice.GAINABLE : CardView.Choice.NOT_ALLOWED;
            }
            group.notifyDataSetChanged();
        }
    }

    /** @return whether the player gets a card from this pile for the ones that are selected now, with Forge */
    private boolean isGainable(CardState cs, CardGroup group) {
        if (sco.gainCosts == null || group == hand || group == played)
            return false;
        int total = 0;
        for (CardInfo ci : openedCards)
            total += getCardCost(ci.cs.c);
        Integer cost = sco.gainCosts.get(cs.c.id);
        return cost != null && cost == total;
    }

	/**
     * initialize a card pile for the table
     *
     * This is called upon setup from within newGame
     *
     * @param c cart type
     */
    /** @return the names, for the engine, of the kingdom cards from cheap to expensive, and of the Events and the like after them */
    private static List<String> getKingdom(MyCard[] cards) {
        List<MyCard> kingdom = new ArrayList<MyCard>(), events = new ArrayList<MyCard>();
        for (MyCard c : cards) {
            if (c.pile == MyCard.SUPPLYPILE)
                kingdom.add(c);
            else if (c.pile == MyCard.EVENTPILE)
                events.add(c);
        }
        Collections.sort(kingdom, new MyCard.CardCostNameComparator());
        Collections.sort(events, new MyCard.CardEventLandmarkComparator());
        List<String> names = new ArrayList<String>();
        for (MyCard c : kingdom)
            names.add(c.originalSafeName);
        for (MyCard c : events)
            names.add(c.originalSafeName);
        return names;
    }

    /**
     * The basic piles show what their cards are worth, but not in games where tokens come to the same place: those of
     * Trade Route on the Victory cards, those of Aqueduct on Silver and Gold, and those of Embargo and Tax on any pile.
     */
    private void showValues() {
        boolean anywhere = isInKingdom(Cards.embargo) || isInKingdom(Cards.tax);
        moneyPile.setShowsValues(!anywhere && !isInKingdom(Cards.aqueduct));
        vpPile.setShowsValues(!anywhere && !isInKingdom(Cards.tradeRoute));
    }

    private boolean isInKingdom(Card card) {
        return kingdom.contains(card.getSafeName());
    }

    public void addCardToTable(MyCard c) {
        if (c.isCurse)
            Cards.curseIsTreasure = c.isTreasure; // a guest's phone doesn't run the game, so it hears about Charlatan here
        // Localize a few strings in the card before actually saving it.
        Strings.localizeMyCard(c);
        GameTableViews.addCard(c.id, c);
        
        if (c.pile == MyCard.MONEYPILE)
            moneyPile.addCard(c);
        else if (c.pile == MyCard.VPPILE)
            vpPile.addCard(c);
        else if (c.pile == MyCard.SUPPLYPILE)
            supplyPile.addCard(c);
        else if (c.pile == MyCard.PRIZEPILE)
            prizePile.addCard(c);
        else if (c.pile == MyCard.NON_SUPPLY_PILE)
            nonSupplyPile.addCard(c);
        else if (c.pile == MyCard.EVENTPILE)
        	eventPile.addCard(c);
    }

    /**
     * Make the 'select' button clickable. Call this when the current selection of cards is valid, e.g. enough cards selected.
     */
    private void canSelect() {
        select.setEnabled(true);
    }
    /**
     * Make the 'select' button not clickable, if selection of cards is invalid
     */
    private void cannotSelect() {
        select.setEnabled(false);
    }

    /**
     * Is the given card an acceptable choice given the constrains saved in sco?
     * @param cs chosen card's state
     * @param parent which pile the card was selected from
     * @return
     */
    boolean isAcceptable(CardState cs, CardGroup parent) {
    	MyCard c = cs.c;
    	if (cs.shade) return false;
        if (sco.fromHand && (parent != hand)) return false;
        else if (sco.fromPlayed && (parent != played)) return false;
        else if (sco.fromTable) {
            //          if (!sco.allowEmpty) {
            //              if (lastSupplySizes[c.id] == 0)
            //                  return false;
            //          }
            if (sco.fromPrizes) {
                if ((parent != vpPile)
                    &&  (parent != moneyPile)
                    &&  (parent != supplyPile)
                    &&  (parent != prizePile)
                    &&  (parent != nonSupplyPile)) return false;
            } else {
                if ((parent != vpPile)
                    &&  (parent != moneyPile)
                    &&  (parent != supplyPile)
                    &&  (parent != eventPile)
                    &&  (!sco.allowNonSupply || (sco.allowNonSupply && parent != nonSupplyPile))) return false;
            }
        } else if (sco.fromPrizes) {
            if (parent != prizePile) return false;
        }

        if (sco.same && !openedCards.isEmpty() && !hasDuplicate(openedCards, c)) return false;

        return sco.checkValid(c, getCardCost(c));
    }

    /**
     * Save the state of what kind of cards we may currently select
     */
    SelectCardOptions sco = null;

    String prompt = "";

    /** The buttons can change under a finger that taps twice, e.g. from Skip to End turn */
    private static final long IGNORE_MS = 300;
    private long askedAt;

    /** The card whose effect asks the player something: it is highlighted instead of named in the question, see setAsker() */
    private CardState asker;
    private CardGroup askerGroup;
    /** The table scrolls to a new card in play first, see showPlayedCards() */
    private static final long SHOW_ASKER_MS = 300;

    private int[] lastSupplySizes;

    private int[] lastEmbargos;
    private int[] lastPileVpTokens;
    private int[] lastPileDebtTokens;
    private int[] lastPileTradeRouteTokens;
    
    private int[][][] lastTokens;
    private int[][] lastPerPlayerTokens;

    private static final long PANEL_MS = 160;
    private int boardPadding = -1;
    /** Where the board was scrolled to before a panel came, or -1 */
    private int scrollBeforePanel = -1;

    /**
     * A panel with a question comes, changes its height or goes. The board gets as much space at its bottom as the
     * panel covers, so that the cards in play, which are often what the question is about, stay in sight above it.
     * @param topEdge where the panel begins, in the window, or 0 when there is none
     */
    public void setPanel(int topEdge) {
        if (topEdge == 0 && sco == null)
            setAsker(null); // its question has been answered
        if (boardPadding < 0)
            boardPadding = board.getPaddingBottom();
        int[] at = new int[2];
        boardScroll.getLocationInWindow(at);
        int covered = topEdge == 0 ? 0 : Math.max(0, at[1] + boardScroll.getHeight() - topEdge);
        if (board.getPaddingBottom() == boardPadding + covered)
            return;
        final int before = getPlayedTop();
        final boolean opens = covered > 0;
        if (opens)
            turnBanner.hide(); // it would be half behind the panel
        if (opens && scrollBeforePanel < 0)
            scrollBeforePanel = boardScroll.getScrollY();
        board.setPadding(board.getPaddingLeft(), board.getPaddingTop(), board.getPaddingRight(), boardPadding + covered);
        boardScroll.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                boardScroll.getViewTreeObserver().removeOnPreDrawListener(this);
                if (opens && playedGV.getVisibility() == VISIBLE)
                    jumpTo(board.getHeight());
                else if (!opens && scrollBeforePanel >= 0)
                    jumpTo(scrollBeforePanel);
                if (!opens)
                    scrollBeforePanel = -1;
                int distance = before - getPlayedTop();
                if (distance != 0 && CardView.animationsOn(top)) {
                    for (View view : new View[] { playedHeader, playedGV }) {
                        view.setTranslationY(distance);
                        view.animate().translationY(0).setDuration(PANEL_MS).start();
                    }
                }
                return true;
            }
        });
    }

    /** Scrolls the board at once, and ends a smooth scroll that would otherwise go on to its own place. */
    private void jumpTo(int y) {
        boardScroll.scrollTo(0, y);
        boardScroll.smoothScrollBy(0, 0);
    }

    private int getPlayedTop() {
        int[] at = new int[2];
        playedGV.getLocationInWindow(at);
        return at[1];
    }

    /** The text above the buttons. It takes up no space when it is empty. */
    private void showRequest(String text) {
        setTextOrHide(actionText, text);
    }

    /**
     * Highlights the card whose effect asks the player something, until the question is answered: the newest one in
     * play, a Reaction in the hand, or an Event and the like. It can also be somewhere else, e.g. in the trash.
     * @param card may be null
     * @return whether the card can be seen while the question is there, so that the question needn't name it. That
     * isn't sure for an Event, because the table can be scrolled.
     */
    private boolean setAsker(Card card) {
        if (asker != null) {
            asker.asks = false;
            askerGroup.notifyDataSetChanged();
            asker = null;
        }
        if (card == null)
            return false;
        boolean reacts = card.is(Type.Reaction);
        CardGroup[] places = !reacts ? new CardGroup[] { played, eventPile }
                : isViewersTurn() ? new CardGroup[] { played, hand } : new CardGroup[] { hand, played };
        for (CardGroup group : places) {
            for (int i = group.getCount() - 1; i >= 0; i--) {
                CardState cs = (CardState) group.getItem(i);
                if (!cs.c.originalSafeName.equals(card.getSafeName()))
                    continue;
                asker = cs;
                askerGroup = group;
                cs.asks = true;
                group.notifyDataSetChanged();
                postDelayed(() -> showAsker(cs), SHOW_ASKER_MS);
                return group != eventPile;
            }
        }
        return false;
    }

    /** @return the tile of the card that asks, or null */
    private View getAskerTile() {
        if (asker == null)
            return null;
        List<CardView> tiles = new ArrayList<CardView>();
        if (askerGroup != eventPile)
            tiles = getRow(askerGroup).getTiles();
        else
            for (int i = 0; i < eventPileGV.getChildCount(); i++)
                tiles.add((CardView) eventPileGV.getChildAt(i));
        for (CardView tile : tiles) {
            if (tile.getState() == asker)
                return tile;
        }
        return null;
    }

    /** @param group the hand or the cards in play */
    private CardRowView getRow(CardGroup group) {
        return group == hand ? (CardRowView) findViewById(R.id.handGV) : playedGV;
    }

    /** Scrolls to the card that asks, unless the question is about the supply piles or a panel has made room for it */
    private void showAsker(CardState card) {
        View tile = card == asker ? getAskerTile() : null;
        if (tile == null)
            return;
        if (askerGroup != eventPile)
            getRow(askerGroup).show(tile);
        if (askerGroup == hand || sco == null || sco.fromTable || sco.gainCosts != null)
            return;
        Rect at = getPlaceOnBoard(tile);
        int hidden = at.bottom - boardScroll.getHeight() - boardScroll.getScrollY();
        if (hidden > 0)
            boardScroll.smoothScrollBy(0, hidden + board.getPaddingBottom());
        else if (at.top < boardScroll.getScrollY())
            boardScroll.smoothScrollTo(0, at.top - board.getPaddingTop());
    }

    private Rect getPlaceOnBoard(View tile) {
        Rect at = new Rect(0, 0, tile.getWidth(), tile.getHeight());
        boardScroll.offsetDescendantRectToMyCoords(tile, at);
        return at;
    }

    /**
     * The table scrolls to the supply piles when they are what the question is about. If the highlighted card is
     * too far down to be seen then, the question names it after all.
     * @param named the question with the card's name
     */
    private void nameHiddenAsker(final String named) {
        final CardState card = asker;
        boardScroll.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                boardScroll.getViewTreeObserver().removeOnPreDrawListener(this);
                View tile = card == asker ? getAskerTile() : null;
                if (tile == null)
                    return true;
                int bottom = getPlaceOnBoard(tile).bottom;
                if (cardNotice.getVisibility() == VISIBLE) // it pushes the cards in play down, but soon goes away
                    bottom -= cardNotice.getHeight();
                if (bottom - tile.getHeight() / 4 <= boardScroll.getHeight())
                    return true;
                prompt = named;
                showRequest(prompt);
                return false; // the text can need another line
            }
        });
    }

    /**
     * One of the two buttons was clicked
     * @param b Button that was clicked
     */
    public void cardSelected(Button b) {
        if (sco == null)
            return;

        if (b == select) { // We selected cards and now send a CARD event.
            int[] cards = new int[openedCards.size()];
            for (int i = 0; i < openedCards.size(); i++) {
                CardInfo ci = openedCards.get(i);
                if (!isAcceptable(ci.cs, ci.parent))
                    return;
                cards[i] = ci.cs.c.id;
            }

            playChoiceSound();
            PickType type = sco.getPickType();
            if (openedCards.size() == 0 && (type == PickType.SELECT_WITH_ALL || type == PickType.PLAY_IN_ORDER || type == PickType.PLAY)) {
                // Hack to notify that "All" was selected
                top.handle(new Event(Event.EType.CARD).setInteger(1).setObject(new EventObject(new int[] { -1 })));
            } else {
                top.handle(new Event(Event.EType.CARD)
                           .setInteger(openedCards.size())
                           .setObject(new EventObject(cards)));
            }
        } else if (b == pass) { // Nothing: an empty selection. Undo can take it back.
            if (!sco.isPassable() || SystemClock.uptimeMillis() - askedAt < IGNORE_MS)
                return;
            playedSound = null;
            top.handle(new Event(Event.EType.CARD).setInteger(0));
        } else
            return;
        guide.hide();
        // we accepted or declined => remove selection markers, make buttons invisible
        for (CardInfo ci : openedCards) {
            CardState cs = ci.cs;
            cs.opened = false;
            cs.order = -1;
            cs.indicator = sco.getPickType().indicator();
            ci.parent.updateState(ci.pos, cs);
        }
        openedCards.clear();
        sco = null;
        setAsker(null);
        updateChoices();
        pass.setVisibility(INVISIBLE);
        select.setVisibility(INVISIBLE);
        prompt = "";
        selectButtonState();
        showRequest(prompt);
    }

    /**
     * Calls selectString after getting the right (localized) strings from R.
     */
    public void selectOption(Event e) {
        String[] options = Strings.getOptions(e.c, e.o.os);
        boolean allequal = true;
        if (options != null) {
            String firstOption = options[0];
	        for (String o: options) {
	            if (!o.equals(firstOption)) {
	                allequal = false;
	                break;
	            }
	        }
        }
        if (allequal) {
        	int[] is = new int[] { 0 };
            top.handle(new Event(Event.EType.OPTION).setObject(new EventObject(is)));
        }
        else {
        	String header = Strings.getSelectOptionHeader(e.c, e.o.os);
        	List<Card> cards = Strings.getRevealedCards(e.c, e.o.os, header);
        	// These come with the card that is gained or played, not with one that asks
        	boolean asks = !IndirectPlayer.OPTION_CALL_WHEN_GAIN.equals(e.o.os[0]) && !IndirectPlayer.OPTION_WAY.equals(e.o.os[0]);
        	if (setAsker(asks ? e.c : null))
        		header = Strings.withoutName(header, e.c, e.o.os);
        	selectString(header, options, e.o.counts, cards, Event.EType.OPTION);
        }
    }

    /**
     * Prompt the user about options that a card gives us. (E.g. Thief: Which card to trash)
     *
     * This isn't ever called directly anymore, because having the server send strings to display
     * is just messy.  But this is still a useful primitive method that other methods call.  For
     * example, the server will send a GETOPTION event to the client (this code), and then we use
     * the information in the GETOPTION event to figure out what strings to display, then call this
     * method.
     *
     * @param title Message to the user about what to choose
     * @param options Options that the user has
     * @param counts how many there are of each, or less than 0 to show none; or null
     * @param cards the cards that the question is about
     */
    public void selectString(String title, String[] options, int[] counts, List<Card> cards, Event.EType eventType) {
        /*
         * TODO(matt): Because we got rid of the STRING event, we need to handle this differently
         * for each eventType we're passed in (it could be OPTION or BOOLEAN).  But I think all of
         * these cases are caught in the VDOM code, anyway, so this shouldn't change anything.  I'm
         * leaving the code here, though, in case I'm wrong about that and we need to fix it.
        if (options.length == 1) {
            Toast.makeText(top, title + ":\n" + options[0], Toast.LENGTH_LONG / 2).show();
            top.handle(new Event(Event.EType.STRING).setString(options[0]));
            return;
        }
        */
        HapticFeedback.vibrate(getContext(),AlertType.SELECT);
        CharSequence[] answers = new CharSequence[options.length];
        for (int i = 0; i < options.length; i++) {
            answers[i] = AmountSpan.addTo(top, playerNames.colorOnPanel(options[i]));
            if (counts != null && counts.length == options.length && counts[i] >= 0) {
                SpannableStringBuilder text = new SpannableStringBuilder(answers[i]).append("  ×").append(String.valueOf(counts[i]));
                text.setSpan(new ForegroundColorSpan(CardView.getThemeColor(top, R.attr.accentColor)), answers[i].length(), text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                answers[i] = text;
            }
        }
        new SelectStringView(top, AmountSpan.addTo(top, playerNames.colorOnPanel(title)), answers, counts != null, cards, eventType);
    }

    /**
     * RemotePlayer wants us to choose between two options.  We call selectString after setting up
     * the strings that represent the options we're choosing between.  The action that represents
     * "true" should always be placed first in the list of options.
     * @param cardResponsible The card that initiated this action.  We use this, along with extras,
     * to determine what the two options are.
     * @param extras Extra information (if necessary) to determine the specifics of the options.
     */
    public void selectBoolean(Card cardResponsible, Object[] extras) {
        String[] strings = Strings.getBooleanStrings(cardResponsible, extras);
        // We lump all of the strings together into a single method to make the logic simpler in
        // Strings.getBooleanStrings.  It makes for a little bit of moving things around here, but
        // I think it's better to keep the Strings call simpler.
        String header = strings[0];
        String[] options = new String[2];
        options[0] = strings[1];
        options[1] = strings[2];
        List<Card> cards = Strings.getRevealedCards(cardResponsible, extras, strings);
        if (setAsker(cardResponsible))
            header = Strings.withoutName(header, cardResponsible, extras);
        selectString(header, options, null, cards, Event.EType.BOOLEAN);
    }

    /**
     * RemotePlayer wants us to choose card(s)
     * @param sco What kind of cards to choose, and what for
     * @param s Prompt to display
     * @param maxOpened How many cards may be selected
     * @param exactOpened May we choose less than the max number of cards?
     */
    public void selectCard(SelectCardOptions sco, String s, int maxOpened, boolean exactOpened) {
        this.sco = sco;

        this.maxOpened = maxOpened;
        this.exactOpened = exactOpened;
        this.minOpened = sco.minCount;

        if (sco.isBuyPhase) {
            s = Strings.getString(R.string.part_buy);
        } else if (sco.isActionPhase || sco.isNightPhase) {
            s = Strings.getString(R.string.part_play);
        } else if (sco.isTreasurePhase) {
            s = Strings.getString(R.string.use_for_money);
            if (sco.cardResponsible != null)
            	s += " [" + Strings.getCardName(sco.cardResponsible) +"]";
        } else if (s == null) {
            // TODO(matt): maybe these methods could be named better...
            s = Strings.getActionCardText(sco);
        }
        // The buttons say enough about the usual steps of a turn. Everything else is the effect of a card.
        boolean usualStep = (sco.isActionPhase || sco.isTreasurePhase || sco.isBuyPhase || sco.isNightPhase) && sco.cardResponsible == null;
        prompt = usualStep ? "" : Strings.getSelectCardText(sco, s);
        setAsker(usualStep ? null : sco.cardResponsible);
        if (asker != null) {
            String named = prompt;
            prompt = Strings.withoutName(prompt, sco.cardResponsible, null);
            if (askerGroup != hand && (sco.fromTable || sco.gainCosts != null))
                nameHiddenAsker(named);
        }
        askedAt = SystemClock.uptimeMillis();
        showRequest(prompt);

        boolean hasNightCards = false;
        for (int i = 0; i < hand.getCount(); ++i) {
        	if (((CardState)hand.getItem(i)).c.isNight) {
        		hasNightCards = true;
        		break;
        	}
        }

        if (!usualStep)
            HapticFeedback.vibrate(getContext(),AlertType.SELECT);
        select.setVisibility(VISIBLE);
        SoundEffects.noPhoneSound(select); // see playChoiceSound()
        if (sco.isPassable()) {
            pass.setVisibility(VISIBLE);
            boolean endsTurn = (sco.isBuyPhase && !hasNightCards) || sco.isNightPhase;
            SoundEffects.setGoesBack(pass, !endsTurn);
            if (endsTurn) {
                pass.setText(Strings.getString(R.string.end_turn));
            } else {
                pass.setText(Strings.getString(usualStep ? R.string.skip_button : R.string.none));
            }
        } else
            pass.setVisibility(INVISIBLE);

        updateChoices();
        if (sco.fromTable || sco.gainCosts != null) {
            boardScroll.post(() -> boardScroll.smoothScrollTo(0, 0));
        }
        selectButtonState();
        if (usualStep)
            guide.onStep(sco, turnBanner.getVisibility() == VISIBLE);
    }

    /**
     * Update the 'state' (grayed out or not, text) of the select button, when a card was (un)selected.
     */
    protected void selectButtonState() {
        if (sco == null || sco.pickType == null) {
            setSelectText(PickType.SELECT);
            canSelect();
            return;
        }

        // nothing picked yet
        if (openedCards.size() == 0) {
            setSelectText(sco.pickType);
            if (sco.pickType == SelectCardOptions.PickType.SELECT_WITH_ALL) {
                canSelect();
            } else if (sco.pickType == SelectCardOptions.PickType.PLAY && maxOpened == 1 && sco.allowedCards.size() == 1) {
                canSelect();
            } else if (sco.pickType == SelectCardOptions.PickType.PLAY_IN_ORDER && maxOpened == 1) {
                canSelect();
            } else {
                cannotSelect();
            }

            // update indicator for default play action card
            if (sco.defaultCardSelected != -1 && sco.fromHand) {
                int pos = hand.getPos(sco.defaultCardSelected);
                if (pos != -1) {
                    CardView cv = (CardView) hand.getView(pos, null, null);
                    cv.setChecked(true, sco.getPickType().indicator());
                    CardInfo ci = new CardInfo(cv.getState(), hand, pos);
                    openedCards.add(ci);
                    hand.updateState(pos, cv.getState());
                }
            } else
            /* if swindler curse is default */
            if (   sco.cardResponsible != null
            	&& sco.cardResponsible.getName().equals("Swindler")
                && sco.defaultCardSelected != -1
                && sco.fromTable) {
                int pos = vpPile.getPos(sco.defaultCardSelected);
                if (pos != -1) {
                    CardView cv = (CardView) vpPile.getView(pos, null, null);
                    cv.setChecked(true, sco.getPickType().indicator());
                    CardInfo ci = new CardInfo(cv.getState(), vpPile, pos);
                    openedCards.add(ci);
                    vpPile.updateState(pos, cv.getState());
                }
            } else {
                return;
            }
        }

        // something picked
        if (sco.pickType == SelectCardOptions.PickType.SELECT_WITH_ALL) {
            setSelectText(PickType.PLAY);
        } else if (sco.getPickType() == SelectCardOptions.PickType.PLAY_IN_ORDER) {
            setSelectText(SelectCardOptions.PickType.PLAY);
        } else {
            setSelectText(sco.pickType);
        }

        if ((exactOpened && (openedCards.size() != maxOpened)) || (openedCards.size() < minOpened)) {
            cannotSelect();
        } else {
            canSelect();
            if (openedCards.size() == 1)
                setButtonText(Strings.format(R.string.button_with_card, select.getText().toString().trim(), openedCards.get(0).cs.c.name));
        }
    }

    private static final float SMALLEST_BUTTON_SP = 11;

    /** The text of the button on the left, in one line: a long one, e.g. with the name of a card, gets smaller */
    private void setButtonText(CharSequence text) {
        select.setText(text);
        float size = selectTextSize;
        int width = select.getWidth() - select.getPaddingLeft() - select.getPaddingRight();
        if (width > 0) {
            TextPaint paint = new TextPaint(select.getPaint());
            float step = getResources().getDisplayMetrics().scaledDensity / 2;
            for (paint.setTextSize(size); size > SMALLEST_BUTTON_SP * step * 2 && paint.measureText(text.toString()) > width; paint.setTextSize(size))
                size -= step;
        }
        select.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
    }

    /**
     * Sets the button text corresponding to why the user has to pick cards
     * @param key PickType
     */
    public void setSelectText(SelectCardOptions.PickType key) {
        indicator = key.indicator();
        String text;

        switch (key) {
            case SELECT:
            case SELECT_IN_ORDER:
                text = Strings.getString(R.string.select_button);
                break;
            case SELECT_WITH_ALL:
                text = Strings.getString(R.string.play_treasures_button);
                break;
            case PLAY:
            case PLAY_IN_ORDER:
                text = Strings.getString(R.string.play_button);
                break;
            case BUY:
                text = Strings.getString(R.string.buy_button);
                break;
            case DISCARD:
                text = Strings.getString(R.string.discard_button);
                break;
            case KEEP:
                text = Strings.getString(R.string.keep_button);
                break;
            case GIVE:
                text = Strings.getString(R.string.give_button);
                break;
            case TRASH:
                text = Strings.getString(R.string.trash_button);
                break;
            case EXILE:
                text = Strings.getString(R.string.exile_button);
                break;
            case UPGRADE:
                text = Strings.getString(R.string.upgrade_button);
                break;
            case MINT:
                text = Strings.getString(R.string.mint_button);
                break;
            case SWINDLE:
                text = Strings.getString(R.string.swindle_button);
                break;
            default:
                text = "";
                break;
        }
        setButtonText(text);
    }

    /**
     * Prompt user about ordering cards (mostly to put them back on the deck in an order of his choosing)
     * @param cards Indices into the cards the user should put into order
     */
    public void orderCards(int[] cards) {
        String name = GameTableViews.cardsInPlay.get(cards[0]).name;
        boolean allequal = true;
        for (int c: cards) {
            if (GameTableViews.cardsInPlay.get(c).name != name) {
                allequal = false;
                break;
            }
        }
        if (allequal) {
            int[] is = new int[cards.length];
            for (int j = 0; j < cards.length; j++) {
                is[j] = j;
            }
            top.handle(new Event(Event.EType.CARDORDER).setObject(new EventObject(is)));
        } else {
            HapticFeedback.vibrate(getContext(),AlertType.SELECT);
            new OrderCardsView(top, Strings.getString(R.string.card_order_on_deck), cards);
        }
    }

    /**
     * Prompt the user about cards that can be discarded, trashed or put back on the deck
     * @param cardResponsible The card that initiated this action
     * @param cards Indices into the cards in play
     */
    public void arrangeCards(Card cardResponsible, int[] cards) {
        HapticFeedback.vibrate(getContext(),AlertType.SELECT);
        new ArrangeCardsView(top, cardResponsible, cards, setAsker(cardResponsible));
    }

    /**
     * Display the numbers of pile sizes for the card piles on the 'table'
     * @param supplySizes Sizes of piles
     * @param embargos number of embargos
     * @param tokens 
     */
    public void setSupplySizes(int[] supplySizes, int[] embargos, int[] pileVpTokens, int[] pileDebtTokens, int[] pileTradeRouteTokens, int[][][] tokens, int[][] perPlayerTokens) {
        setSupplySizes(supplySizes, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens, tokens, perPlayerTokens, false);
    }

    /** @param gains how many of each card a player has gained in the turn that the board shows, or null; those tiles stand out */
    void setGains(int[] gains) {
        for (CardGroup group : new CardGroup[] { moneyPile, vpPile, supplyPile, eventPile, nonSupplyPile, prizePile }) {
            if (group != null)
                group.setGains(gains);
        }
    }

    /** @param animate whether a pile whose number went down, e.g. after a buy, shows it with a short dip */
    private void setSupplySizes(int[] supplySizes, int[] embargos, int[] pileVpTokens, int[] pileDebtTokens, int[] pileTradeRouteTokens, int[][][] tokens, int[][] perPlayerTokens, boolean animate) {
        moneyPile.updateCounts(supplySizes, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens, tokens, perPlayerTokens, animate);
        vpPile.updateCounts(supplySizes, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens, tokens, perPlayerTokens, animate);
        supplyPile.updateCounts(supplySizes, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens, tokens, perPlayerTokens, animate);
        prizePile.updateCounts(supplySizes, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens, tokens, perPlayerTokens, animate);
        nonSupplyPile.updateCounts(supplySizes, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens, tokens, perPlayerTokens, animate);
        eventPile.updateCounts(supplySizes, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens, tokens, perPlayerTokens, animate);
        if (!animate)
            return;
        dipFewer(moneyPileGV, moneyPile);
        dipFewer(vpPileGV, vpPile);
        dipFewer(supplyPileGV, supplyPile);
        dipFewer(prizePileGV, prizePile);
        dipFewer(nonSupplyPileGV, nonSupplyPile);
        dipFewer(eventPileGV, eventPile);
    }

    /** The piles whose number went down dip a little, after the grid has laid out its tiles anew */
    private void dipFewer(final GridView grid, CardGroup group) {
        final java.util.Set<Integer> cards = group.takeFewer();
        if (cards.isEmpty() || grid == null)
            return;
        grid.post(() -> {
            for (int i = 0; i < grid.getChildCount(); i++) {
                View child = grid.getChildAt(i);
                if (child instanceof CardView) {
                    CardView tile = (CardView) child;
                    if (tile.getState() != null && tile.getState().c != null && cards.contains(tile.getState().c.id))
                        tile.dipAndPop();
                }
            }
        });
    }

    private static final long TABLE_FADE_WAIT_MS = 120, TABLE_FADE_MS = 600;

    /** The game is over, and the scores follow in a moment, see RemotePlayer.END_PAUSE: a banner says so, and why. */
    public void showEnd() {
        turnRuns = false;
        Music.gameEnds();
        SoundEffects.play(top, SoundEffects.Sound.OVER);
        List<String> reasons = new ArrayList<String>();
        for (MyCard card : GameTableViews.cardsInPlay) {
            boolean province = card.originalSafeName.equals(Cards.province.getSafeName());
            if ((province || card.originalSafeName.equals(Cards.colony.getSafeName()))
                    && lastSupplySizes != null && card.id < lastSupplySizes.length && lastSupplySizes[card.id] <= 0)
                reasons.add(top.getString(province ? R.string.end_no_provinces : R.string.end_no_colonies));
        }
        if (emptyPiles.length >= pilesToEnd)
            reasons.add(top.getString(R.string.end_empty_piles, emptyPiles.length));
        turnBanner.showEnd(TextUtils.join("\n", reasons));
    }

    /**
     * The scores don't replace the table from one moment to the next: a picture of the table is above them and fades
     * away. The game has already waited before that, see RemotePlayer.END_PAUSE.
     */
    private void fadeOutTable() {
        flights.stop();
        deckIcon.reset();
        trashIcon.reset();
        ViewGroup screen = (ViewGroup) top.getWindow().getDecorView();
        if (!CardView.animationsOn(top) || !isShown() || top.isCovered() || screen.getWidth() == 0)
            return;
        Bitmap picture;
        try {
            picture = Bitmap.createBitmap(screen.getWidth(), screen.getHeight(), Bitmap.Config.ARGB_8888);
            screen.draw(new Canvas(picture));
        } catch (OutOfMemoryError | RuntimeException e) {
            return; // then without it
        }
        ImageView table = new ImageView(top);
        table.setImageBitmap(picture);
        table.layout(0, 0, screen.getWidth(), screen.getHeight());
        screen.getOverlay().add(table);
        table.animate().alpha(0).setStartDelay(TABLE_FADE_WAIT_MS).setDuration(TABLE_FADE_MS).withEndAction(() -> screen.getOverlay().remove(table)).start();
    }

    /**
     * Is executed instead of setStatus if the gs.isFinal flag is set.
     *
     * This gets executed /for each player/.
     *
     * @param gs
     */
    public void finalStatus(GameStatus gs, Object[] extras) {
        if (!gs.isFinal) // does not happen as far as we know
            return;
        for (CardGroup group : new CardGroup[] { moneyPile, vpPile, supplyPile })
            group.setBanned(null);

        int maxVP = Integer.MIN_VALUE;
        int minTurns = 10000;
        /**
         * The player(s) to show as winner
         */
        ArrayList<Integer> winners = new ArrayList<Integer>();


        for (int i=0; i<players.getCount(); i++) { //winners are calculated in this loop
            if (gs.handSizes[i] > maxVP) {
                winners.clear(); winners.add(i);
                maxVP = gs.handSizes[i];
                minTurns = gs.turnCounts[i];
            } else if (gs.handSizes[i] == maxVP) {
                if (gs.turnCounts[i] < minTurns) {
                    winners.clear(); winners.add(i);
                    minTurns = gs.turnCounts[i];
                } else if (gs.turnCounts[i] == minTurns)
                    winners.add(i);
            }
        }

        if (gs.realNames != null)
            realNames = gs.realNames;
        try {
            if(!finalStatsReported) {
                finalStatsReported = true;
                Music.gameEnds();
                boolean personWon = false;
                for (int i : winners)
                    personWon |= isPerson(i);
                SoundEffects.play(top, personWon ? SoundEffects.Sound.WIN : SoundEffects.Sound.LOSE);
                ArrayList<String> pl = new ArrayList<String>(players.getCount());
                for(int i=0; i < players.getCount(); i++) {
                    pl.add(gs.realNames[i]);
                }
                if (!Game.tested) {
                    achievements.gameOver(pl, winners);
                    noteGame(gs, winners);
                }
            }
        }
        catch(Exception e) {
            e.printStackTrace();
        }

        boolean won = false;
        for (int i : winners)
            if (i == gs.whoseTurn)
                won = true;

        gameOverShown = true;
        flights.beQuiet();
        deckStatus.setVisibility(GONE); // the scores are a list of the players, too
        // The board shows how many of each card the selected player has: what was on the table takes its space
        mats.setVisibility(GONE);
        playedHeader.setVisibility(GONE);
        playedGV.setVisibility(GONE);
        cardNotice.clear();
        jumpTo(0);
        showTitle(top.getString(R.string.GameOver));
        gameOver.setVisibility(VISIBLE);
        gameOverScroll.setVisibility(VISIBLE);
        showBottomBar();
        if (finalViews.isEmpty()) {
            scoreBoxes = new ScoreBoxes(top);
            gameOver.addView(scoreBoxes, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        FinalView fv = new FinalView(top, this, gs.whoseTurn, gs.realNames[gs.whoseTurn], gs.turnCounts[gs.whoseTurn],
                                     gs.embargos, gs.pileVpTokens, gs.pileDebtTokens, gs.pileTradeRouteTokens, gs.tokens, gs.perPlayerTokens,
                                     gs.numCards[gs.whoseTurn], gs.supplySizes,
                                     gs.handSizes[gs.whoseTurn], won, Strings.getPoints(extras));
        finalViews.add(fv);
        if (gs.pointsHistory != null && gs.whoseTurn < gs.pointsHistory.length)
            fv.setHistory(gs.pointsHistory[gs.whoseTurn], PointsGraphView.grows(top, gs.pointsHistory));
        fv.setCards(gs.cardsHistory, gs.gainsHistory);
        // Best player first
        int position = 0;
        while (position < scoreBoxes.getChildCount() && !fv.isBetterThan(scoreBoxes.getBox(position)))
            position++;
        scoreBoxes.addView(fv, position);

        if (scoreBoxes.getChildCount() == gs.turnCounts.length) {
        	if (gs.pointsHistory != null) {
        		pointsGraph = new PointsGraphView(top);
        		pointsGraph.setPoints(gs.pointsHistory);
        		pointsGraph.setCounter(turn -> {
        			for (FinalView player : finalViews)
        				player.showPointsAt(turn);
        		});
        		pointsGraph.setHolder(turn -> {
        			heldTurn = turn;
        			for (FinalView player : finalViews) {
        				if (player.isChosen())
        					player.showOnBoard(turn);
        			}
        		});
        		LinearLayout.LayoutParams graphLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        		graphLp.topMargin = (int) (8 * getResources().getDisplayMetrics().density);
        		gameOver.addView(pointsGraph, graphLp);
        	}
        	TextView gameTimeText = new TextView(top);
        	String timeString = DateUtils.formatElapsedTime(gameTime / 1000);
        	gameTimeText.setText(String.format(getContext().getString(R.string.final_game_time), timeString));
        	float dp = getResources().getDisplayMetrics().density;
        	gameTimeText.setTextSize(12);
        	gameTimeText.setPadding((int) (4 * dp), (int) (2 * dp), 0, 0);
        	gameOver.addView(gameTimeText);

        	selectFirstFinal();
        	fitCards();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (gameOverShown && MeasureSpec.getMode(heightMeasureSpec) != MeasureSpec.UNSPECIFIED)
            fitScores(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec));
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (gameOverShown)
            post(this::fitCards);
    }

    /**
     * After a game, the board is as high as all of its cards, so that nobody has to scroll to see them. The scores get
     * the rest: the players' boxes, and the graph fills what they leave. With too little space for everything, the
     * scores scroll, but the boxes stay in sight, unless they would take more than half of it all.
     */
    private void fitScores(int width, int height) {
        int room = getRoom(width, height);
        int content = measureColumn(gameOver, width, pointsGraph) + getLowestGraph();
        int scores = Math.max(room - measureBoard(width), Math.min(getClosedScores() - getLowestGraph(), room / 2));
        if (pointsGraph == null) {
            scores = Math.min(scores, content);
        } else {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) pointsGraph.getLayoutParams();
            int graph = getLowestGraph() - lp.topMargin + Math.max(0, scores - content);
            if (lp.height != graph) {
                lp.height = graph;
                gameOver.forceLayout();
                gameOverScroll.forceLayout();
            }
        }
        if (gameOverScroll.getLayoutParams().height != scores) {
            gameOverScroll.getLayoutParams().height = scores;
            gameOverScroll.forceLayout();
        }
    }

    /**
     * Makes space for the players' boxes and a low graph below the board, if there isn't enough: the boxes go into two
     * columns, and then the tiles on the board get as much lower as it takes.
     */
    private void fitCards() {
        if (!gameOverShown || getWidth() == 0)
            return;
        int width = getWidth(), room = getRoom(width, getHeight());
        setSqueeze(0);
        scoreBoxes.setTwoColumns(false);
        measureColumn(gameOver, width, pointsGraph);
        int most = measureBoard(width);
        if (most + getClosedScores() <= room)
            return;
        scoreBoxes.setTwoColumns(true);
        int missing = most + getClosedScores() - room;
        if (missing <= 0)
            return;
        setSqueeze(1);
        int least = measureBoard(width);
        if (least < most)
            setSqueeze(Math.min(1, (float) missing / (most - least)));
    }

    private void setSqueeze(float squeeze) {
        for (CardGroup group : new CardGroup[] { moneyPile, vpPile, supplyPile, eventPile, nonSupplyPile, prizePile })
            group.setSqueeze(squeeze);
    }

    /** @return the height for the board and the scores: what the bars and the buttons leave */
    private int getRoom(int width, int height) {
        int room = height - getPaddingTop() - getPaddingBottom();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child != boardScroll.getParent() && child != gameOverScroll && child.getVisibility() != GONE)
                room -= measureIn(this, child, width);
        }
        return room;
    }

    /** @return the height of the scores with all boxes closed and a low graph, after measureColumn() */
    private int getClosedScores() {
        int height = gameOver.getPaddingTop() + gameOver.getPaddingBottom() + getLowestGraph();
        for (int i = 0; i < gameOver.getChildCount(); i++) {
            View child = gameOver.getChildAt(i);
            if (child != pointsGraph)
                height += child == scoreBoxes ? scoreBoxes.getClosedHeight() : child.getMeasuredHeight();
        }
        return height;
    }

    private int getLowestGraph() {
        return pointsGraph == null ? 0 : Math.round(PointsGraphView.LOWEST_DP * getResources().getDisplayMetrics().density)
                + ((LinearLayout.LayoutParams) pointsGraph.getLayoutParams()).topMargin;
    }

    private int measureBoard(int width) {
        board.measure(MeasureSpec.makeMeasureSpec(width - getPaddingLeft() - getPaddingRight(), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return board.getMeasuredHeight();
    }

    /** @return the height that the children need below each other, without one of them */
    private int measureColumn(ViewGroup column, int width, View without) {
        int height = column.getPaddingTop() + column.getPaddingBottom();
        for (int i = 0; i < column.getChildCount(); i++) {
            View child = column.getChildAt(i);
            if (child != without && child.getVisibility() != GONE)
                height += measureIn(column, child, width - getPaddingLeft() - getPaddingRight());
        }
        return height;
    }

    private static int measureIn(ViewGroup column, View child, int width) {
        MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
        child.measure(getChildMeasureSpec(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                column.getPaddingLeft() + column.getPaddingRight() + lp.leftMargin + lp.rightMargin, lp.width),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin;
    }

    /**
     * A player's box on the game-over screen was tapped. Another player is selected: their box gets the gold edge, the
     * board shows their numbers of each card, and the other boxes close; the box itself stays closed. A tap on the
     * selected player's box opens or closes the number of cards and where the points come from.
     */
    void selectFinal(FinalView chosen) {
        if (chosen.isChosen()) {
            chosen.setOpen(!chosen.isOpen());
            if (chosen.isOpen()) // it can be longer than the space there is
                post(() -> chosen.requestRectangleOnScreen(new Rect(0, 0, chosen.getWidth(), chosen.getHeight())));
        } else {
            for (FinalView fv : finalViews) {
                fv.setChosen(fv == chosen);
                if (fv != chosen)
                    fv.setOpen(false);
            }
            setMarkEmpty(false); // a 0 is a card the player doesn't have, not an empty pile
            chosen.showOnBoard(heldTurn);
        }
    }

    /** Whether the board's empty piles get the red cross, see CardGroup.setMarkEmpty() */
    private void setMarkEmpty(boolean mark) {
        for (CardGroup group : new CardGroup[] { moneyPile, vpPile, supplyPile, eventPile, nonSupplyPile, prizePile }) {
            if (group != null)
                group.setMarkEmpty(mark);
        }
    }

    /** At first the player on this device is selected, or the best one if nobody plays on it */
    private void selectFirstFinal() {
        FinalView chosen = null;
        for (FinalView fv : finalViews) {
            if (fv.player == viewer)
                chosen = fv;
        }
        if (chosen == null)
            chosen = scoreBoxes.getBox(0);
        if (chosen != null)
            selectFinal(chosen);
    }

    /** Puts the game into the history of the statistics */
    private void noteGame(GameStatus gs, List<Integer> winners) {
        GameHistory.Game game = new GameHistory.Game(System.currentTimeMillis(), gameTime);
        for (int i = 0; i < players.getCount(); i++)
            game.players.add(new GameHistory.Player(gs.realNames[i], gs.handSizes[i], gs.turnCounts[i], winners.contains(i), isPerson(i)));
        if (gs.pointsHistory != null)
            game.points = gs.pointsHistory;
        game.cards.addAll(kingdom);
        game.preset = preset;
        game.setup.addAll(GameActivity.getLastCards(top));
        GameHistory.add(top, game);
    }

    /**
     * User got an achievement
     * @param achievement Achievement name
     */
    public void achieved(String achievement) {
        try {
            achievements.achieved(achievement);
        }
        catch(Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * The RemotePlayer updated us about the setup of the game, and we display the changes to the user.
     * @param gs GameStatus object contains all this information
     * @param s ?? don't know yet ??
     * @param newTurn ?? don't know yet ??
     */
    public void setStatus(GameStatus gs, Object[] objects, Event event) {
        setStatus(gs, objects, event, true, true);
    }

    /**
     * @param log whether the event is for the log, its sounds and notices. With several people, only the status of
     *            the first one is.
     * @param board whether the status is for the cards on the table, because it is the status of the person who has
     *            the device
     */
    public void setStatus(GameStatus gs, Object[] objects, Event event, boolean log, boolean board) {
        if (log)
            logStatus(gs, objects, event);
        if (!board || event.isOld || gs.isFinal)
            return;
        showStatus(gs, event.gameEventType == EventType.NewHand);
    }

    private void logStatus(GameStatus gs, Object[] objects, Event event) {
        boolean newTurn = event.b;
        String s = Strings.getStatusText(event, objects);
        if (event.isOld) {
            addOldEvent(gs, s, event);
            return;
        }
        addToLog(gs, s, event);
        if (event.gameEventType == EventType.MountainPassWinner) {
        	String winningPlayer = event.s;
        	int winningBid = (Integer) event.o.os[3];
        	String toastString = null;
        	if (winningBid > 0)
        		toastString = String.format(getContext().getString(R.string.toast_mountainPassWinner), winningBid, winningPlayer);
        	else
        		toastString = getContext().getString(R.string.toast_mountainPassNoBid);
        	Toast.makeText(top, toastString, Toast.LENGTH_LONG).show();
        }
        
        if (gs.isFinal) {
            // Print Placeholder Card in the end
            for (GameStatus.UpdateCardInfo uci : gs.cardUpdates) {
                supplyPile.updateCardInfo(uci);
            }
            setSupplySizes(this.lastSupplySizes, this.lastEmbargos, this.lastPileVpTokens, this.lastPileDebtTokens, this.lastPileTradeRouteTokens, this.lastTokens, this.lastPerPlayerTokens);
            pauseGameTimer();
            if (finalViews.isEmpty())
                fadeOutTable();
            turnBanner.hide();
            HapticFeedback.vibrate(getContext(),AlertType.FINAL);
            finalStatus(gs, objects);
            return;
        }
        setPlayerName(gs);
        playSound(gs, event, objects);
        showMoved(event);
        if (event.gameEventType == EventType.CardDiscarded && event.c != null && event.s.endsWith(": "))
            cardNotice.showDiscarded(event.s.substring(0, event.s.length() - 2), event.c);

        if (newTurn) {
            myTurn = gs.whoseTurn == viewer;
            playersTurn = gs.whoseTurn;
            if (isPerson(gs.whoseTurn)) {
                HapticFeedback.vibrate(getContext(),AlertType.TURNBEGIN);
                SoundEffects.play(top, SoundEffects.Sound.TURN);
            }
            animator.newTurn(deckStatus, gs.whoseTurn, false);
            showWhoPlays();
            // With several people on this device, the screen for passing it on says whose turn it is. An extra turn,
            // right after one's own, needs no banner either.
            if (people.size() == 1 && myTurn && lastTurn != viewer)
                turnBanner.show();
            else
                turnBanner.hide();
            lastTurn = gs.whoseTurn;
            turnRuns = true;
            turnNumbers = null;
        }
        if (event.gameEventType == EventType.NewHand)
            turnRuns = false; // the numbers in the top bar are already those for the next turn
        if (gs.realNames != null)
            realNames = gs.realNames;
    }

    /** @return whether cards glide to their new places: not while something else is in front of the table */
    private boolean cardsMove() {
        return countsShown && CardView.animationsOn(top) && gameLog.getVisibility() != VISIBLE && !top.isCovered() && isShown()
                && PreferenceManager.getDefaultSharedPreferences(top).getBoolean("moving_cards", true);
    }

    /** The table gets covered, see GameActivity.ask() */
    public void stopMovingCards() {
        flights.stop();
    }

    private int[] getAllCards(int player) {
        return player >= 0 && player < allCards.length && allCards[player] != null ? allCards[player] : new int[0];
    }

    /**
     * Shows the cards and the players' counts of a status.
     * @param newHand whether the player has just drawn the hand for the next turn
     */
    private void showStatus(GameStatus gs, boolean newHand) {
        flights.before(cardsMove(), getAllCards(viewer), trashPile, lastPileTradeRouteTokens);
        for (int i=0; i<players.getCount(); i++) {
        	int color = GameTable.getPlayerTextBackgroundColor(getContext(), i);
        	boolean showColor = hasTokens(i, gs.tokens);
            players.getItem(i).set(players.getItem(i).name, gs.turnCounts[i], gs.deckSizes[i], gs.stashOnDeck[i], gs.handSizes[i], gs.stashesInHand[i], gs.numCards[i], gs.vp[i], gs.pirates[i], gs.victoryTokens[i], gs.debtTokens[i], gs.guildsCoinTokens[i], gs.villagers[i],
            		gs.minusOneCoinTokenOn[i], gs.minusOneCardTokenOn[i], gs.journeyTokens[i],
            		gs.hasDeluded[i], gs.hasEnvious[i], gs.hasLostInTheWoods[i], gs.hasMiserable[i], gs.hasTwiceMiserable[i],
            		gs.hasFlag[i], gs.hasHorn[i], gs.hasKey[i], gs.hasLantern[i], gs.hasTreasureChest[i],
            		gs.whoseTurn == i, showColor, color);
            players.getItem(i).isViewer = i == viewer;
        }
        players.notifyDataSetChanged();
        if (gs.myDeck != null) // not in a status that is only for the log
            setPiles(gs.myDeck, gs.myDiscard, gs.trashPile);
        if (gs.allCards != null)
            allCards = gs.allCards;
        if (gs.islands != null)
            islands = gs.islands;
        if (gs.taverns != null)
            taverns = gs.taverns;
        if (gs.exiles != null)
            exiles = gs.exiles;
        if (gs.emptyPiles != null) {
            if (countsShown && gs.emptyPiles.length > emptyPiles.length)
                SoundEffects.play(top, SoundEffects.Sound.EMPTY);
            emptyPiles = gs.emptyPiles;
            pilesToEnd = gs.pilesToEnd;
        }
        if (gs.realNames != null)
            realNames = gs.realNames;

        showRequest("");

        GameTableViews.newCardGroup(hand, gs.myHand, gs.handCoins, gs.handPoints);
        if (gs.myHand != null)
            myHandCards = gs.myHand;
        if (gs.playedCards != null) {
            myPlayedCards = new int[gs.whoseTurn == viewer ? gs.playedCards.length : 0];
            for (int i = 0; i < myPlayedCards.length; i++)
                myPlayedCards[i] = Math.abs(gs.playedCards[i]); // negative: played in an earlier turn
        }
        showDeckTotal();
        // Actions played from now on wiggle once, but not the cards of a game that is continued, see CardRowView
        playedGV.setWiggleNew(countsShown && PreferenceManager.getDefaultSharedPreferences(top).getBoolean("moving_cards", true));
        if (gs.playedCards != null)
            markPlayed(gs.playedCards);
        GameTableViews.newCardGroup(played, gs.playedCards, gs.playedCoins, null);
        setVisibleIfUsed(playedHeader, played);
        setVisibleIfUsed(playedGV, played);
        showPlayedCards();
        GameTableViews.newCardGroup(archive, gs.myArchive);
        if (gs.myArchive.length > 0) {
        	archiveColumn.setVisibility(VISIBLE);
        } else {
        	archiveColumn.setVisibility(GONE);
        }
        
        GameTableViews.newCardGroup(crypt, gs.myCrypt);
        if (gs.myCrypt.length > 0) {
        	cryptColumn.setVisibility(VISIBLE);
        } else {
        	cryptColumn.setVisibility(GONE);
        }
        
        GameTableViews.newCardGroup(prince, gs.myPrince);
        if (gs.myPrince.length > 0) {
        	princeColumn.setVisibility(VISIBLE);
        } else {
        	princeColumn.setVisibility(GONE);
        }
        
        GameTableViews.newSingleCardGroup(inheritance, gs.myInheritance);
        if (gs.myInheritance >= 0) {
            inheritanceColumn.setVisibility(VISIBLE);
        } else {
        	inheritanceColumn.setVisibility(GONE);
        }
        
        GameTableViews.newCardGroup(blackMarket, gs.blackMarketPile);
        if (gs.blackMarketPile.length > 0) {
        	blackMarketColumn.setVisibility(VISIBLE);
        } else {
        	blackMarketColumn.setVisibility(GONE);
        }
        
        this.lastSupplySizes = gs.supplySizes;
        this.lastEmbargos = gs.embargos;
        this.lastPileVpTokens = gs.pileVpTokens;
        this.lastPileDebtTokens = gs.pileDebtTokens;
        this.lastPileTradeRouteTokens = gs.pileTradeRouteTokens;
        this.lastTokens = gs.tokens;
        this.lastPerPlayerTokens = gs.perPlayerTokens;
        costs = gs.buyCosts != null ? gs.buyCosts : gs.costs;


        for (GameStatus.UpdateCardInfo uci : gs.cardUpdates) {
            supplyPile.updateCardInfo(uci);
        }

        for (CardGroup group : new CardGroup[] { moneyPile, vpPile, supplyPile })
            group.setBanned(gs.whoseTurn == viewer ? gs.bannedCards : null);
        setSupplySizes(gs.supplySizes, gs.embargos, gs.pileVpTokens, gs.pileDebtTokens, gs.pileTradeRouteTokens, gs.tokens, gs.perPlayerTokens, countsShown);
        countsShown = true; // not the first numbers after the start or Continue, which come all at once
        setCardStates(top.findViewById(android.R.id.content));
        myVillage = gs.myVillage;
        matTiles.show(myVillage, getMat(islands, viewer), getMat(taverns, viewer), getMat(exiles, viewer));
        flights.after(gs, newHand, viewer, getAllCards(viewer));
    }

    /**
     * Buying and playing cards are heard with the button, not only when the game has answered. For Treasures it sounds
     * like any button, and each of them is heard quietly when it lands on the table.
     */
    private void playChoiceSound() {
        playedSound = SoundEffects.Sound.SELECT;
        if (sco.isBuyPhase)
            playedSound = SoundEffects.Sound.BUY;
        else if ((sco.isActionPhase || sco.isTreasurePhase || sco.isNightPhase)
                && !(openedCards.isEmpty() ? sco.isTreasurePhase : openedCards.get(0).cs.c.isTreasure))
            playedSound = SoundEffects.Sound.PLAY;
        SoundEffects.play(top, playedSound);
    }

    /** @param sound of the answer to a choice, unless the button has played it, see playChoiceSound() */
    private void playAnswerSound(SoundEffects.Sound sound) {
        if (playedSound != sound)
            SoundEffects.play(top, sound);
        playedSound = null;
    }

    /** Plays the sound for something that the player does, or that happens to them. Of other players, only the cards they play are heard, quietly. See also CardFlights for drawn cards. */
    private void playSound(GameStatus gs, Event event, Object[] objects) {
        if (event.gameEventType == null || event.s == null)
            return;
        List<String> people = getPeople();
        boolean isPlayer = false;
        for (String person : people)
            isPlayer |= event.s.startsWith(person + ": ");
        switch (event.gameEventType) {
            case PlayingCard:
                if (event.c == null)
                    break;
                if (isPlayer && !event.c.is(Type.Treasure))
                    playAnswerSound(SoundEffects.Sound.PLAY);
                else if (!cardsMove()) // otherwise when the card has arrived, see CardFlights
                    SoundEffects.play(top, SoundEffects.Sound.PLACE);
                break;
            case DeckReplenished:
                if (isPlayer && !isFirstTurn(gs, event.s))
                    SoundEffects.play(top, SoundEffects.Sound.SHUFFLE);
                break;
            case BuyingCard:
                if (isPlayer && event.c != null) {
                    playAnswerSound(SoundEffects.Sound.BUY);
                    boughtCard = event.c.getName(); // its gain follows, without the sound for gaining
                }
                break;
            case CardObtained: // a gained card has its sound in showCard(), this one was passed by another player
                if (isPlayer && event.t == Event.EType.STATUS)
                    SoundEffects.play(top, Cards.curse.equals(event.c) ? SoundEffects.Sound.CURSE : SoundEffects.Sound.GAIN);
                break;
            case PlayerDefended: // the attack itself isn't reported then
                if (isPlayer)
                    SoundEffects.play(top, SoundEffects.Sound.BLOCK);
                break;
            case CardDiscarded: // not at the end of a turn
                if (isPlayer)
                    SoundEffects.play(top, SoundEffects.Sound.DISCARD);
                break;
            case CardSetAside:
            case CardSetAsidePrivate:
            case CardSetAsideOnTavernMat:
            case CardSetAsideOnIslandMat:
            case CardExiled:
                if (isPlayer)
                    SoundEffects.play(top, SoundEffects.Sound.ASIDE);
                break;
            case VPTokensObtained:
                if (isPlayer)
                    SoundEffects.play(top, SoundEffects.Sound.POINTS);
                break;
            case GuildsTokenObtained:
            case VillagersTokensObtained:
                if (isPlayer)
                    SoundEffects.play(top, SoundEffects.Sound.TOKEN);
                break;
            case ReceivingBoonHex:
                if (isPlayer && event.c != null)
                    SoundEffects.play(top, event.c.is(Type.Hex) ? SoundEffects.Sound.HEX : SoundEffects.Sound.BOON);
                break;
            case PlayerAttacking:
                if (!isPlayer && objects != null && objects.length > 1 && people.contains(objects[1]))
                    SoundEffects.play(top, SoundEffects.Sound.ATTACK);
                break;
            default:
                break;
        }
    }

    /** @return whether the player that the text begins with hasn't come to the second turn: every deck is new then */
    private boolean isFirstTurn(GameStatus gs, String text) {
        for (int i = 0; i < players.getCount() && gs.turnCounts != null && i < gs.turnCounts.length; i++) {
            if (text.startsWith(players.getItem(i).name + ": "))
                return gs.turnCounts[i] <= 1;
        }
        return false;
    }

    /**
     * A label next to the player's name for a card that went somewhere other than to the discard pile.
     * Cards gained, trashed or revealed have theirs from showCard(), and those that others mustn't see come without the card.
     */
    private void showMoved(Event event) {
        if (event.t != Event.EType.STATUS || event.gameEventType == null || event.c == null || event.i < 0)
            return;
        CardAnimator.ShowCardType type;
        switch (event.gameEventType) {
            case CardObtained: // from another player's hand
                type = CardAnimator.ShowCardType.OBTAINED;
                break;
            case CardPassed:
                type = CardAnimator.ShowCardType.PASSED;
                break;
            case CardRevealedFromHand:
                type = CardAnimator.ShowCardType.REVEALED;
                break;
            case CardOnTopOfDeck:
                type = CardAnimator.ShowCardType.ON_DECK;
                break;
            case CardSetAside:
            case CardSetAsidePrivate:
            case CardSetAsideOnTavernMat:
            case CardSetAsideOnIslandMat:
            case CardExiled:
                type = CardAnimator.ShowCardType.SET_ASIDE;
                break;
            default:
                return;
        }
        animator.showCard(deckStatus.getChildAt(event.i), GameTableViews.getCard(event.c), type, false);
    }

    private boolean hasTokens(int playerIndex, int[][][] tokens) {
		for (int[][] playerTokensForCard : tokens) {
			if (playerTokensForCard[playerIndex].length > 0)
				return true;
		}
		return false;
	}

	static int getCardCost(MyCard c) {
        if (c == null)
            return 0;
        if (costs != null && c.id < costs.length)
            return costs[c.id];
        return c.cost;
    }

    private void setCardStates(View v) {
        setCardCosts(top.findViewById(android.R.id.content));
    }

    private void setCardCosts(View v) {
        if (v instanceof CardView) {
            ((CardView) v).setCost(getCardCost(((CardView) v).getCard()), ((CardView) v).getCard().isOverpay, ((CardView) v).getCard().debtCost);
        } else if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++)
                setCardCosts(((ViewGroup) v).getChildAt(i));
        }
    }

    private void addPlayer(String name) {
        players.add(new PlayerSummary(name));
    }

    /**
     * A player obtained a card/event and we notify the user
     * @param i card index
     * @param s player number, as a string
     * @return a message, either something like 'card obtained' from resources, or "&lt;playername&gt;: &lt;cardname&gt;"
     */
    public String cardObtained(int i, String s, boolean isOld) {
    	boolean isEventOrProject = GameTableViews.cardsInPlay.get(i).isEvent || GameTableViews.cardsInPlay.get(i).isProject;
        return top.getString(isEventOrProject ? R.string.eventBought : R.string.obtained, showCard(i, s, CardAnimator.ShowCardType.OBTAINED, isOld));
    }

    /**
     * A player trashed a card and we notify the user
     * @param i card index
     * @param s player number, as a string
     * @return a message, either something like 'card trashed' from resources, or "&lt;playername&gt;: &lt;cardname&gt;"
     */
    public String cardTrashed(int i, String s, boolean isOld) {
        return top.getString(R.string.trashed, showCard(i, s, CardAnimator.ShowCardType.TRASHED, isOld));
    }

    /**
     * A player revealed a card and we notify the user
     * @param i card index
     * @param s player number, as a string
     * @param hand null, or if the player reveals the whole hand: all its cards for the first one, and an empty array for
     *             the others. A hand has a single label, and the log has all of its cards.
     * @return a message, either something like 'card revealed' from resources, or "&lt;playername&gt;: &lt;cardname&gt;"
     */
    public String cardRevealed(int i, String s, int[] hand, boolean isOld) {
        if (hand == null)
            return top.getString(R.string.revealed, showCard(i, s, CardAnimator.ShowCardType.REVEALED, isOld));
        int player = Integer.parseInt(s);
        String name = players.getItem(player).name;
        if (hand.length > 0 && !isOld)
            animator.showRevealed(deckStatus.getChildAt(player), top.getString(R.string.label_revealed_hand), hand, hands -> {
                List<PileDialog.Section> sections = new ArrayList<PileDialog.Section>();
                for (int j = 0; j < hands.size(); j++) {
                    if (j == 0 || !Arrays.equals(hands.get(j), hands.get(j - 1))) // the same hand only once
                        sections.add(new PileDialog.Section(top.getString(R.string.pile_revealed_hand, name, hands.get(j).length), hands.get(j)));
                }
                new PileDialog(top, sections).show();
            });
        return top.getString(R.string.revealed, name + ": " + GameTableViews.cardsInPlay.get(i).name);
    }
    /**
     * Notify the user of a card played/revealed/... by a player.
     * @param card card index
     * @param playerInt player number, as a string
     * @param type how to show the card
     * @param isOld whether it happened before the game was interrupted
     * @return "&lt;playername&gt;: &lt;cardname&gt;"
     */
    private String showCard(int card, String playerInt, CardAnimator.ShowCardType type, boolean isOld) {
        int player = 0;
        MyCard c = GameTableViews.cardsInPlay.get(card);
        try {
            player = Integer.parseInt(playerInt);
        } catch (NumberFormatException e) {
            return "";
        }
        View anchor = deckStatus.getChildAt(player);
        if (isOld) {
            if (type == CardAnimator.ShowCardType.OBTAINED || type == CardAnimator.ShowCardType.TRASHED)
                oldLabels.add(new OldLabel(player, c, type));
        } else if (type == CardAnimator.ShowCardType.TRASHED) {
            flights.noteTrashed(card, player);
            cardNotice.showTrashed(players.getItem(player).name, c);
            if (anchor != null)
                animator.showCard(anchor, c, type, false);
            if (isPerson(player))
                SoundEffects.play(top, SoundEffects.Sound.TRASH);
        } else if (anchor != null) {
            animator.showCard(anchor, c, type, false);
            if (type == CardAnimator.ShowCardType.OBTAINED && !c.isEvent && !c.isProject)
                flights.noteGained(card, player);
            if (isPerson(player) && type == CardAnimator.ShowCardType.OBTAINED) {
                if (c.originalSafeName.equals(boughtCard))
                    boughtCard = null; // the buy had its own sound
                else
                    SoundEffects.play(top, c.originalSafeName.equals(Cards.curse.getSafeName()) ? SoundEffects.Sound.CURSE : SoundEffects.Sound.GAIN);
            }
        }

        return players.getItem(player).name + ": " + c.name;
    }

    @Override
    public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
        if (view != null)
            onCardClick((CardView) view, (CardGroup) parent.getAdapter(), position);
    }

    private void onCardClick(CardView clickedCard, CardGroup group, int position) {

        if (sco == null)
            return;

        if (clickedCard.isChecked()) {
            // A quick second tap on the pile just picked buys it, as Buy would
            if (sco.isBuyPhase && openedCards.size() == 1 && doubleTapCard == clickedCard.getState()
                    && SystemClock.uptimeMillis() - doubleTapAt < DOUBLE_TAP_MS
                    && select.isEnabled() && select.getVisibility() == VISIBLE) {
                doubleTapCard = null;
                cardSelected(select);
                return;
            }
            HapticFeedback.vibrate(getContext(), AlertType.CLICK);
            SoundEffects.play(top, SoundEffects.Sound.DESELECT);
            for(int i=0;i<openedCards.size();i++){
                CardInfo ci = openedCards.get(i);
                if(ci.cs == clickedCard.getState() && ci.pos == position) { // this is the card we clicked
                    openedCards.remove(i);
                    ci.cs.indicator = sco.getPickType().indicator();
                    ci.cs.order = -1;
                    ci.cs.opened = false;
                    clickedCard.setState(ci.cs);
                    selectButtonState();
                    break;
                }
            }
        } else {
            if (isAcceptable(clickedCard.getState(), clickedCard.parent)) {
                HapticFeedback.vibrate(getContext(), AlertType.CLICK);
                SoundEffects.play(top, SoundEffects.Sound.SELECT);
                if (sco.isDifferent() && hasDuplicate(openedCards, clickedCard.getState().c)) {
                	int duplicateIndex = getFirstIndex(openedCards, clickedCard.getState().c);
                	CardInfo ci = openedCards.get(duplicateIndex);
                    ci.cs.opened = false;
                    ci.cs.order = -1;
                    ci.cs.indicator = sco.getPickType().indicator();
                    ci.parent.updateState(ci.pos, ci.cs);
                    openedCards.remove(duplicateIndex);
                } else if (openedCards.size() >= maxOpened) {
                    CardInfo ci = openedCards.get(0);
                    ci.cs.opened = false;
                    ci.cs.order = -1;
                    ci.cs.indicator = sco.getPickType().indicator();
                    ci.parent.updateState(ci.pos, ci.cs);
                    openedCards.remove(0);
                }
                
                clickedCard.setChecked(true, sco.getPickType().indicator());
                CardInfo ci = new CardInfo(clickedCard.getState(), group, position);
                openedCards.add(ci);
                selectButtonState();
                doubleTapCard = clickedCard.getState();
                doubleTapAt = SystemClock.uptimeMillis();
            }
        }
        // Picking a card can rule out others, e.g. when all cards have to be the same, or change what they are worth
        if (sco.same || sco.gainCosts != null)
            updateChoices();
        if (sco.ordered)
            for(int i=0;i < openedCards.size(); i++) {
                CardInfo ci = openedCards.get(i);
                ci.cs.opened = true;
                ci.cs.indicator = sco.getPickType().indicator();
                ci.cs.order = i;
                ci.parent.updateState(ci.pos, ci.cs);
            }
    }

	private boolean hasDuplicate(ArrayList<CardInfo> cards, MyCard c) {
		return getFirstIndex(cards, c) != -1;
	}

	private int getFirstIndex(ArrayList<CardInfo> cards, MyCard c) {
		for (int i = 0; i < cards.size(); ++i) {
			if (cards.get(i).cs.c.originalSafeName.equals(c.originalSafeName)) {
				return i;
			}
		}
		return -1;
	}

	@Override
    public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
        CardView clickedCard = (CardView) view;
        return clickedCard.onLongClick(clickedCard);
    }
	
	public static int getPlayerColor(Resources resources, int playerIndex) {
		switch(playerIndex) {
			case 0:
				return resources.getColor(R.color.player1Color);
			case 1:
				return resources.getColor(R.color.player2Color);
			case 2:
				return resources.getColor(R.color.player3Color);
			case 3:
				return resources.getColor(R.color.player4Color);
			case 4:
				return resources.getColor(R.color.player5Color);
			case 5:
			default:
				return resources.getColor(R.color.player6Color);
		}
	}
	
	public static int getPlayerStrokeColor(Resources resources, int playerIndex) {
		switch(playerIndex) {
		case 0:
			return resources.getColor(R.color.player1LineColor);
		case 1:
			return resources.getColor(R.color.player2LineColor);
		case 2:
			return resources.getColor(R.color.player3LineColor);
		case 3:
			return resources.getColor(R.color.player4LineColor);
		case 4:
			return resources.getColor(R.color.player5LineColor);
		case 5:
		default:
			return resources.getColor(R.color.player6LineColor);
		}
	}
	
	public static int getPlayerTextBackgroundColor(Context context, int playerIndex) {
		int attrId;
		switch(playerIndex) {
		case 0:
			attrId = R.attr.player1TextBackgroundColor;
			break;
		case 1:
			attrId = R.attr.player2TextBackgroundColor;
			break;
		case 2:
			attrId = R.attr.player3TextBackgroundColor;
			break;
		case 3:
			attrId = R.attr.player4TextBackgroundColor;
			break;
		case 4:
			attrId = R.attr.player5TextBackgroundColor;
			break;
		case 5:
		default:
			attrId = R.attr.player6TextBackgroundColor;
		}
		TypedValue typedValue = new TypedValue();
		context.getTheme().resolveAttribute(attrId, typedValue, true);
		int color = typedValue.data;
		return color;
	}
}
