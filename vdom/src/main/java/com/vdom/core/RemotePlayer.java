package com.vdom.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.vdom.api.Card;
import com.vdom.api.GameEvent;
import com.vdom.api.GameEvent.EventType;
import com.vdom.api.GameEventListener;
import com.vdom.comms.Comms;
import com.vdom.comms.Event;
import com.vdom.comms.Event.EType;
import com.vdom.comms.Event.EventObject;
import com.vdom.comms.EventHandler;
import com.vdom.comms.GameStatus;
import com.vdom.comms.GameStatus.JourneyTokenState;
import com.vdom.comms.MyCard;
import com.vdom.comms.NewGame;
import com.vdom.comms.SelectCardOptions;
import com.vdom.comms.SelectCardOptions.PickType;

/**
 * Class that you can use to play remotely.
 * This seems to be the human player
 */
public class RemotePlayer extends IndirectPlayer implements GameEventListener, EventHandler {
    private static final String TAG = "RemotePlayer";

    static int nextPort = 2255;
    static final int NUM_RETRIES = 3; // times to try anything before giving up.
    static int maxPause = 300000; // Maximum time to wait for new player to connect = 5 minutes in ms;
    private static VDomServer vdomServer = null; // points to the VDomServer object

    // private static final String DISTINCT_CARDS = "Distinct Cards";

    Comms comm = null;
    // communication thread handled internally now
    // Thread commThread;
    private int myPort = 0;

    protected String name;
    private HashMap<String, Integer> cardNamesInPlay = new HashMap<String, Integer>();
    private ArrayList<Card> cardsInPlay = new ArrayList<Card>();
    /** The players in the order of the status, the same for all people of a game, see newGame() */
    private ArrayList<Player> allPlayers = new ArrayList<Player>();
    /** What every player had after each of their turns, for the graph at the end */
    private final HashMap<Player, ArrayList<TurnNote>> turnNotes = new HashMap<Player, ArrayList<TurnNote>>();
    /** The cards that every player has got since their last turn */
    private final HashMap<Player, ArrayList<Card>> newCards = new HashMap<Player, ArrayList<Card>>();
    private MyCard[] myCardsInPlay;
    /** See NewGame */
    private String preset;
    private List<Card> druidBoons;
    private Card wayOfTheMouseCard;

    private ArrayList<Card> playedCardsUi = new ArrayList<Card>();
    private ArrayList<Boolean> playedCardsUiNew = new ArrayList<Boolean>();
    /** See GameStatus.playedCoins */
    private ArrayList<Integer> playedCardsUiCoins = new ArrayList<Integer>();

    private boolean hasJoined = false;
    private Object hasJoinedMonitor;

    long whenStarted = 0;

    private Thread gameThread = null; // vdom-engine-thread
    private int dieTries = 0; // How often we tried to kill the vdom-thread
    private GameRecord record; // null if this game isn't saved
    private boolean restoring = false; // The choices still come from the record, and the app waits for CONTINUED
    private volatile boolean killed = false; // The player has left, so the thread of this game has to end

    /** Ends the thread of this game if the player has left. Only call this from the game thread. */
    private void stopIfKilled() {
        if (killed) {
            if (comm != null)
                comm.stop(); // it may have been created after kill_game()
            gameThread = null;
            throw new ExitException();
        }
    }

    public void waitForJoin() {
        synchronized(hasJoinedMonitor) {
            long startTime = System.currentTimeMillis();
            while (!hasJoined && !killed) {
                debug("Waiting for " + maxPause + " ms...");
                try {
                    hasJoinedMonitor.wait(maxPause);
                } catch (InterruptedException e) {
                    // TODO Auto-generated catch block
                    e.printStackTrace();
                }
                debug("Done waiting. hasJoined: " + (hasJoined?"True":"False"));
                if ((System.currentTimeMillis() - startTime) > maxPause) {
                    debug("Timed out waiting for player to join.");
                    break;
                }
            }
        }
    }
    public void playerJoined(){
        synchronized(hasJoinedMonitor) {
            hasJoined = true;
            hasJoinedMonitor.notify();
        }
    }

    public static void setVdomserver(VDomServer vdomserver) {
        RemotePlayer.vdomServer = vdomserver;
        maxPause = VDomServer.maxPause;
    }
    public static VDomServer getVdomserver() {
        return vdomServer;
    }
    public int getPort() {
        return myPort;
    }
    public boolean hasJoined() {
        return hasJoined;
    }

    public static MyCard makeMyCard(Card c, int index, boolean isBane, boolean isObeliskCard, boolean isWayOfTheMouseCard, boolean isBlackMarket, boolean uniqueCardPile){
        MyCard card = new MyCard(index, c.getName(), c.getSafeName(), c.getName());
        card.desc = c.getDescription();
        card.expansion = c.getExpansion() != null ? c.getExpansion().toString() : "";
        card.originalExpansion = c.getExpansion() != null ? c.getExpansion().toString() : "";
        card.cost = c.getCost(null);
        card.debtCost = c.getDebtCost(null);
        card.costPotion = c.costPotion();
        card.isBane = isBane;
        card.isWayOfTheMouseCard = isWayOfTheMouseCard;
        card.isObeliskCard = isObeliskCard;
        card.isShelter = c.is(Type.Shelter);
        card.isLooter = c.is(Type.Looter);
        card.isOverpay = c.isOverpay(null);
        card.isEvent = c.is(Type.Event);
        card.isProject = c.is(Type.Project);
        card.isReserve = c.is(Type.Reserve);
        card.isTraveller = c.is(Type.Traveller);
        card.isKnight = c.is(Type.Knight);
        card.isCastle = c.is(Type.Castle);
        card.isGathering = c.is(Type.Gathering);
        card.isBoon = c.is(Type.Boon);
        card.isDoom = c.is(Type.Doom);
        card.isFate = c.is(Type.Fate);
        card.isHeirloom = c.is(Type.Heirloom);
        card.isHex = c.is(Type.Hex);
        card.isNight = c.is(Type.Night);
        card.isSpirit = c.is(Type.Spirit);
        card.isState = c.is(Type.State);
        card.isZombie = c.is(Type.Zombie);
        card.isCommand = c.is(Type.Command);
        card.isLandmark = c.is(Type.Landmark);
        card.isWay = c.is(Type.Way);
        card.isAlly = c.is(Type.Ally);
        card.isAttack = c.is(Type.Attack) || c.equals(Cards.virtualKnight);
        if (c.equals(Cards.virtualRuins))
            card.isRuins = true;
        else
            card.isRuins = c.is(com.vdom.core.Type.Ruins, null);


        if (uniqueCardPile) {
            card.pile = MyCard.SUPPLYPILE;
        } else {
            card.pile = MyCard.VARIABLE_CARDS_PILE;
        }

        if (c.is(Type.Prize, null)) {
            card.pile = MyCard.PRIZEPILE;
            card.isPrize = true;
        }

        if (   c.equals(Cards.spoils)
            || c.equals(Cards.mercenary)
            || c.equals(Cards.madman)
            || c.equals(Cards.soldier)
            || c.equals(Cards.fugitive)
            || c.equals(Cards.disciple)
            || c.equals(Cards.teacher)
            || c.equals(Cards.treasureHunter)
            || c.equals(Cards.warrior)
            || c.equals(Cards.hero)
            || c.equals(Cards.champion)
            || c.equals(Cards.bat)
            || c.equals(Cards.ghost)
            || c.equals(Cards.imp)
            || c.equals(Cards.willOWisp)
            || c.equals(Cards.wish)
            || c.equals(Cards.horse)
           )
        {
            card.pile = MyCard.NON_SUPPLY_PILE;
        }

        if (c.equals(Cards.necropolis) ||
            c.equals(Cards.overgrownEstate) ||
            c.equals(Cards.hovel))
        {
            card.pile = MyCard.SHELTER_PILES;
        }
        
        if (c.is(Type.Zombie)) {
            card.pile = MyCard.ZOMBIE_PILES;
        }
        
        if (c.equals(Cards.cursedGold) ||
        	c.equals(Cards.goat) ||
    		c.equals(Cards.hauntedMirror) ||
    		c.equals(Cards.luckyCoin) ||
    		c.equals(Cards.magicLamp) ||
    		c.equals(Cards.pasture) ||
    		c.equals(Cards.pouch)) {
        	card.pile = MyCard.HEIRLOOM_PILES;
        }

        if ((c.equals(Cards.copper)) ||
            (c.equals(Cards.silver)) ||
            (c.equals(Cards.potion)) ||
            (c.equals(Cards.gold)) ||
            (c.equals(Cards.platinum))) card.pile = MyCard.MONEYPILE;

        if ((c.equals(Cards.estate)) ||
            (c.equals(Cards.duchy)) ||
            (c.equals(Cards.province)) ||
            (c.equals(Cards.colony)) ||
            (c.equals(Cards.curse))) card.pile = MyCard.VPPILE;


        if (c.equals(Cards.potion)) card.isPotion = true;
        if (c.equals(Cards.curse)) {
            card.isCurse = true;
            card.vp =  c.getVictoryPoints();
        }
        if (c.is(Type.Victory)) {
            card.isVictory = true;
            card.vp =  c.getVictoryPoints();
        }
        if (c.is(Type.Treasure, null)) {
            card.isTreasure = true;
            card.gold = c.getAddGold();
        }
        if (c.is(Type.Action, null)) {
            card.isAction = true;
        }
        if (c.is(Type.Duration, null)) {
            card.isDuration = true;
        }
        if (c.is(Type.Reaction, null))
            card.isReaction = true;
        if (isBlackMarket) {
            card.isBlackMarket = true;
            card.pile = MyCard.BLACKMARKET_PILE;
        }
        if (c.is(Type.Event, null)) {
            card.isEvent = true;
            card.pile = MyCard.EVENTPILE;
        }
        if (c.is(Type.Project, null)) {
            card.isProject = true;
            card.pile = MyCard.EVENTPILE;
        }
        if (c.is(Type.Landmark, null)) {
            card.isLandmark = true;
            card.pile = MyCard.EVENTPILE;
        }
        if (c.is(Type.Way, null)) {
            card.isWay = true;
            card.pile = MyCard.EVENTPILE;
        }
        if (c.equals(Cards.stash)) {
        	card.isStash = true;
        }
        
        if (isWayOfTheMouseCard) {
        	card.pile = MyCard.NON_SUPPLY_PILE;
        }

        return card;
    }

    public Card intToCard(int i) {
        return cardsInPlay.get(i);
    }
    public Card[] intArrToCardArr(int[] cards) {
        Card[] cs = new Card[cards.length];
        for (int i = 0; i < cards.length; i++) {
            cs[i] = intToCard(cards[i]);
        }
        return cs;
    }
    public Card nameToCard(String o) {
        return intToCard(cardNamesInPlay.get(o));
    }
    @Override
    public int cardToInt(Card card) {
        // TODO:  NullPointerException for tournament prizes
        if (cardNamesInPlay.containsKey(card.getName()))
            return cardNamesInPlay.get(card.getName());
        else
            return -1;
    }

    public int[] cardArrToIntArr(Card[] cards) {
        int[] is = new int[cards.length];
        for (int i = 0; i < cards.length; i++) {
            is[i] = cardToInt(cards[i]);
        }
        return is;
    }

    public int[] arrayListToIntArr(ArrayList<Card> cards) {
        int[] is = new int[cards.size()];

        for (int i = 0; i < cards.size(); ++i) {
            is[i] = cardToInt((Card)cards.get(i));
        }

        return is;
    }

    public void setupCardsInPlay(MoveContext context) {
        ArrayList<MyCard> myCardsInPlayList = new ArrayList<MyCard>();

        int index = 0;

        // ensure card #0 is a card not to shade, e.g. Curse. See Rev r581
        Card curse = Cards.curse;
        MyCard mc = makeMyCard(curse, index, false, false, false, false, true);
        myCardsInPlayList.add(mc);
        cardNamesInPlay.put(curse.getName(), index);
        cardsInPlay.add(index, curse);
        index++;

        for (Card c : context.getCardsInGame(GetCardsInGameOptions.All)) {
            if (c.getSafeName().equals(Cards.curse.getSafeName()))
                continue;

            boolean isBlackMarket = false;
            for (Card bm : context.game.blackMarketPile) {
                if (c.getSafeName().equals(bm.getSafeName())) {
                    isBlackMarket = true;
                }
            }
            boolean isBane = context.game.baneCard != null ? c.getSafeName().equals(context.game.baneCard.getSafeName()) : false;
			if (context.game.baneCard != null) {
				CardPile banePile = game.getPile(context.game.baneCard);
				if (banePile != null) {
					for (Card card : banePile.getTemplateCards()) {
						if (c.getSafeName().equals(card.getSafeName())) {
							isBane = true;
						}
					}
				}
			}
            boolean isObelisk = context.game.obeliskCard != null ? context.game.cardsInSamePile(c, context.game.obeliskCard) : false;
            boolean isWayOfTheMouseCard = (c).equals(context.game.wayOfTheMouseCard);
            boolean uniqueCardPile = context.game.getPile(c).placeholderCard().equals(c);
            mc = makeMyCard(c, index, isBane, isObelisk, isWayOfTheMouseCard, isBlackMarket, uniqueCardPile);
            myCardsInPlayList.add(mc);

            cardNamesInPlay.put(c.getName(), index);
            cardsInPlay.add(index, c);
            index++;
        }
        myCardsInPlay = myCardsInPlayList.toArray(new MyCard[0]);
        if (context.game.druidBoons.size() > 0) {
        	druidBoons = context.game.druidBoons;
        }
        wayOfTheMouseCard = context.game.wayOfTheMouseCard;
        preset = !context.cardsSpecifiedOnStartup() && CardSet.isPreset(context.getGameType()) ? context.getGameType().name() : null;
    }

    /** A status that only has what the log of the app needs. A full one is a lot of work for something nobody sees. */
    private Event logPacket(MoveContext context, Player player) {
        if (player == null)
            player = context.getPlayer();
        if (!allPlayers.contains(player))
            allPlayers.add(player);
        int[] turnCounts = new int[allPlayers.size()];
        for (int i = 0; i < turnCounts.length; i++)
            turnCounts[i] = allPlayers.get(i).getTurnCount();
        matchToCardsInPlay(context, playedCardsUi, playedCardsUiNew); // depends on when it is called
        GameStatus gs = new GameStatus();
        gs.setTurnCounts(turnCounts)
                .setCurPlayer(allPlayers.indexOf(player))
                .setCurName(player.getPlayerName(Game.maskPlayerNames))
                .setIsFleetRound(context.game.isFleetRound);
        return new Event(EType.STATUS).setObject(new EventObject(gs));
    }

    /** @return all cards of a player, sorted like the hand */
    private static Card[] getSortedCards(Player player) {
        Card[] cards = player.getAllCards().toArray(new Card[0]);
        java.util.Arrays.sort(cards, new Util.CardHandComparator());
        return cards;
    }

    /** @return the empty supply piles, a pile of several cards once, as Game.emptyPiles() counts them */
    private int[] getEmptyPiles(Game game) {
        ArrayList<CardPile> counted = new ArrayList<CardPile>();
        ArrayList<Integer> empty = new ArrayList<Integer>();
        for (CardPile pile : game.piles.values()) {
            if (pile.getCount() <= 0 && pile.isSupply() && !counted.contains(pile)) {
                counted.add(pile);
                empty.add(cardToInt(pile.placeholderCard()));
            }
        }
        int[] result = new int[empty.size()];
        for (int i = 0; i < result.length; i++)
            result[i] = empty.get(i);
        return result;
    }

    /**
     * @param isPlayed whether the card is already in play, but hasn't given its coins yet
     * @return the coins that this card gives if the player plays it now, or -1 if it always gives the same, see GameStatus.handCoins
     */
    int getCoinsNow(Card card, Player player, boolean isPlayed) {
        if (card == null)
            return -1;
        if (card.equals(Cards.philosophersStone))
            return player.getPhilosophersStoneCoins();
        if (card.equals(Cards.bank))
            return player.countTreasuresInPlay() + (isPlayed ? 0 : 1); // it counts itself
        if (card.equals(Cards.tradeRoute))
            return game.tradeRouteValue;
        if (card.equals(Cards.foolsGold)) // the first one in a turn gives less
            return curContext != null && curContext.getPlayer() == player && playedCardsUi.contains(Cards.foolsGold) ? 4 : 1;
        // The hand that is drawn at the end of the turn is for the next one
        boolean isTurn = curContext != null && curContext.getPlayer() == player && curContext.phase != null
                && curContext.phase != MoveContext.TurnPhase.CleanUp;
        if (card.equals(Cards.copper) && isTurn && curContext.coppersmithsPlayed > 0)
            return card.getAddGold() + curContext.coppersmithsPlayed;
        if ((card.equals(Cards.silver) || card.equals(Cards.gold)) && isTurn && curContext.envious)
            return 1;
        return -1;
    }

    /** @return the cards that Contraband forbids; an Event or a Project that was already bought isn't meant */
    private static ArrayList<Card> getBannedPiles(MoveContext context) {
        ArrayList<Card> banned = new ArrayList<Card>();
        for (Card card : context.getCantBuy()) {
            if (!card.is(Type.Event) && !card.is(Type.Project))
                banned.add(card);
        }
        return banned;
    }

    /** @return what each of these cards is worth for the player now, see GameStatus.handPoints */
    private static int[] getPointsNow(Card[] cards, Player player) {
        int[] points = new int[cards.length];
        Map<Object, Integer> counts = null;
        Map<Card, Integer> totals = null;
        for (int i = 0; i < cards.length; i++) {
            points[i] = -1;
            if (cards[i] == null || !cards[i].is(Type.Victory, player))
                continue;
            if (counts == null) {
                counts = player.getVictoryCardCounts();
                totals = player.getVictoryPointTotals(counts);
            }
            Integer count = counts.get(cards[i]), total = totals.get(cards[i]);
            if (cards[i].equals(Cards.distantLands)) // it only counts on the Tavern mat
                points[i] = 0;
            else if (count != null && count > 0 && total != null)
                points[i] = total / count;
        }
        return points;
    }

    /** @return what the cards will cost in the Buy phase of this turn if there are no more Actions, see GameStatus.buyCosts */
    private int[] getBuyCosts(MoveContext context, int[] costs) {
        if (context.phase != MoveContext.TurnPhase.Action || context.blackMarketBuyPhase || game.getCurrentPlayer() != context.getPlayer())
            return null;
        int[] buyCosts = new int[costs.length];
        for (int i = 0; i < costs.length; i++)
            buyCosts[i] = intToCard(i).getCost(context, true);
        return java.util.Arrays.equals(costs, buyCosts) ? null : buyCosts;
    }

    /** @return whether the answer depends on what cards cost now, as for Workshop and Remodel. Peddler still costs 8 then. */
    private static boolean asksForCost(Event question) {
        SelectCardOptions sco = question.o == null ? null : question.o.sco;
        return sco != null && !sco.isActionPhase && (sco.fromTable || sco.pickType == PickType.TRASH || sco.pickType == PickType.UPGRADE);
    }

    public Event fullStatusPacket(MoveContext context, Player player, boolean isFinal) {
        if (player == null)
            player = context.getPlayer();

        int[] supplySizes = isFinal ? getCardCounts(player) : new int[cardsInPlay.size()];
        int[] embargos = new int[cardsInPlay.size()];
        int[] pileVpTokens = new int[cardsInPlay.size()];
        int[] pileDebtTokens = new int[cardsInPlay.size()];
        int[] pileTradeRouteTokens = new int[cardsInPlay.size()];
        int[][][] tokens = new int[cardsInPlay.size()][][];
        int[][] perPlayerTokens = new int[cardsInPlay.size()][];
        int[] costs = new int[cardsInPlay.size()];

        int i_virtualRuins = -1;
        int i_virtualKnight = -1;
        int ruinsSize = 0;
        int knightSize = 0;

        for (int i = 0; i < cardsInPlay.size(); i++) {
            if (!isFinal)
                supplySizes[i] = context.getCardsLeftInPile(intToCard(i));
            embargos[i] = context.getEmbargos(intToCard(i));
            pileVpTokens[i] = context.getPileVpTokens(intToCard(i));
            pileDebtTokens[i] = context.getPileDebtTokens(intToCard(i));
            pileTradeRouteTokens[i] = intToCard(i).equals(Cards.tradeRoute) ? game.tradeRouteValue : context.getPileTradeRouteTokens(intToCard(i));
            
            costs[i] = intToCard(i).getCost(context);
        }

        // show opponent hand if possessed
        Player shownPlayer = (player.isPossessed() || player.isControlled()) ? player : this;
        CardList shownHand = shownPlayer.getHand();
        Card[] handCards = Game.sortCards ? shownHand.sort(new Util.CardHandComparator()) : shownHand.toArray();
        int[] handCoins = new int[handCards.length];
        for (int i = 0; i < handCards.length; i++)
            handCoins[i] = getCoinsNow(handCards[i], shownPlayer, false);

        // ArrayList<Card> playedCards = context.getPlayedCards();

        if (!allPlayers.contains(player))
            allPlayers.add(player);
        int numPlayers = allPlayers.size();

        int curPlayerIndex = allPlayers.indexOf(player);

        int numCards[] = new int[numPlayers];
        int allCards[][] = new int[numPlayers][];
        int islands[][] = new int[numPlayers][];
        int taverns[][] = new int[numPlayers][];
        int exiles[][] = new int[numPlayers][];
        int vp[] = new int[numPlayers];
        int turnCounts[] = new int[numPlayers];
        int deckSizes[] = new int[numPlayers];
        boolean stashOnDeck[] = new boolean[numPlayers];
        int discardSizes[] = new int[numPlayers];
        int handSizes[] = new int[numPlayers];
        int stashesInHand[] = new int[numPlayers]; 
        int pirates[] = new int[numPlayers];
        int victoryTokens[] = new int[numPlayers];
        int debtTokens[] = new int[numPlayers];
        int guildsCoinTokens[] = new int[numPlayers];
        int villagers[] = new int[numPlayers];
        JourneyTokenState journeyToken[] = new JourneyTokenState[numPlayers];
        boolean minusOneCoinTokenOn[] = new boolean[numPlayers];
        boolean minusOneCardTokenOn[] = new boolean[numPlayers];
        boolean hasDeluded[] = new boolean[numPlayers];
        boolean hasEnvious[] = new boolean[numPlayers];
        boolean hasLostInTheWoods[] = new boolean[numPlayers];
        boolean hasMiserable[] = new boolean[numPlayers];
        boolean hasTwiceMiserable[] = new boolean[numPlayers];
        boolean hasFlag[] = new boolean[numPlayers];
        boolean hasHorn[] = new boolean[numPlayers];
        boolean hasKey[] = new boolean[numPlayers];
        boolean hasLantern[] = new boolean[numPlayers];
        boolean hasTreasureChest[] = new boolean[numPlayers];
        String realNames[] = new String[numPlayers];

        for (int i=0; i<numPlayers; i++) {
            Player p = allPlayers.get(i);
            if (!isFinal)
                handSizes[i] = p.getHand().size();
            else
                handSizes[i] = p.getVPs();
            stashesInHand[i] = p.getStashesInHand();
            turnCounts[i] = p.getTurnCount();
            deckSizes[i] = p.getDeckSize();
            stashOnDeck[i] = p.isStashOnDeck();
            discardSizes[i] = p.getDiscardSize();
            numCards[i] = p.getAllCards().size();
            allCards[i] = cardArrToIntArr(getSortedCards(p));
            islands[i] = cardArrToIntArr(p.getIsland().toArray()); // face up, so every player sees them
            taverns[i] = cardArrToIntArr(p.getTavern().sort(new Util.CardTavernComparator()));
            exiles[i] = cardArrToIntArr(p.getExile().sort(new Util.CardExileComparator()));
            vp[i] = p.getVPs();
            pirates[i] = p.getPirateShipTreasure();
            victoryTokens[i] = p.getVictoryTokens();
            debtTokens[i] = p.getDebtTokenCount();
            guildsCoinTokens[i] = p.getGuildsCoinTokenCount();
            villagers[i] = p.getVillagers();
            journeyToken[i] = context.game.journeyTokenInPlay ? (p.getJourneyToken() ? JourneyTokenState.FACE_UP : JourneyTokenState.FACE_DOWN) : null;
            minusOneCoinTokenOn[i] = p.getMinusOneCoinToken();
            minusOneCardTokenOn[i] = p.getMinusOneCardToken();
            hasDeluded[i] = context.game.hasState(p, Cards.deluded);
            hasEnvious[i] = context.game.hasState(p, Cards.envious);
            hasLostInTheWoods[i] = context.game.hasState(p, Cards.lostInTheWoods);
            hasMiserable[i] = context.game.hasState(p, Cards.miserable);
            hasTwiceMiserable[i] = context.game.hasState(p, Cards.twiceMiserable);
            hasFlag[i] = context.game.hasState(p, Cards.flag);
            hasHorn[i] = context.game.hasState(p, Cards.horn);
            hasKey[i] = context.game.hasState(p, Cards.key);
            hasLantern[i] = context.game.hasState(p, Cards.lantern);
            hasTreasureChest[i] = context.game.hasState(p, Cards.treasureChest);
            realNames[i] = p.getPlayerName(false);
        }
        
        for (int i = 0; i < cardsInPlay.size(); i++) {
        	Card card = cardsInPlay.get(i);
        	int[][] playersForCard = new int[numPlayers][];
        	for (int j = 0; j < numPlayers; j++) {
        		Player p = allPlayers.get(j);
        		List<PlayerSupplyToken> playerTokensList = context.game.getPlayerSupplyTokens(card, p);
        		if (card.is(Type.Project) && p.hasProject(card)) {
        			ArrayList<PlayerSupplyToken> tempTokens = new ArrayList<PlayerSupplyToken>();
        			tempTokens.addAll(playerTokensList);
        			playerTokensList = tempTokens;
        			playerTokensList.add(PlayerSupplyToken.ProjectCube);
        		}
            	int[] playerTokensOnCard = new int[playerTokensList.size()];
            	for (int k = 0; k < playerTokensOnCard.length; ++k) {
            		playerTokensOnCard[k] = playerTokensList.get(k).getId();
            	}
            	playersForCard[j] = playerTokensOnCard;
        	}
        	tokens[i] = playersForCard;
        }
        
        for (int i = 0; i < cardsInPlay.size(); i++) {
        	Card card = cardsInPlay.get(i);
        	//For now, only works for Sinister Plot (can make generic later if needed)
        	if (!card.equals(Cards.sinisterPlot)) continue;
        	int[] playersForCard = new int[numPlayers];
        	for (int j = 0; j < numPlayers; j++) {
        		Player p = allPlayers.get(j);
        		playersForCard[j] = p.sinisterPlotTokens;
        	}
        	perPlayerTokens[i] = playersForCard;
        }
        
        GameStatus gs = new GameStatus();
        
        matchToCardsInPlay(context, playedCardsUi, playedCardsUiNew);

        int[] playedArray = new int[playedCardsUi.size()];
        int[] playedCoins = new int[playedCardsUi.size()];
        for (int i = 0; i < playedCardsUi.size(); i++) {
            Card c = playedCardsUi.get(i);
            boolean newcard = playedCardsUiNew.get(i).booleanValue();
            playedArray[i] = (cardToInt(c) * (newcard ? 1 : -1));
            playedCoins[i] = playedCardsUiCoins.get(i);
        }
        
        ArrayList<Card> princeStuff = new ArrayList<Card>();
        princeStuff.addAll(player.getPrince().a);

        gs.setTurnStatus(new int[] {context.getActionsLeft(),
            context.getBuysLeft(),
                context.getCoinForStatus(),
                0
        })
        .setFinal(isFinal)
                .setPossessed(player.isPossessed())
                .setTurnCounts(turnCounts)
                .setIsFleetRound(context.game.isFleetRound)
                .setSupplySizes(supplySizes)
                .setEmbargos(embargos)
                .setPileVpTokens(pileVpTokens)
                .setPileDebtTokens(pileDebtTokens)
                .setPileTradeRouteTokens(pileTradeRouteTokens)
                .setTokens(tokens)
                .setPerPlayerTokens(perPlayerTokens)
                .setCosts(costs)
                .setBuyCosts(isFinal ? null : getBuyCosts(context, costs))
                .setHand(cardArrToIntArr(handCards))
                .setHandCoins(handCoins)
                .setHandPoints(getPointsNow(handCards, shownPlayer))
                .setPlayedCards(playedArray)
                .setPlayedCoins(playedCoins)
                .setCurPlayer(curPlayerIndex)
                .setCurName(player.getPlayerName(!isFinal && Game.maskPlayerNames))
                .setRealNames(realNames)
                .setHandSizes(handSizes)
                .setStashesInHand(stashesInHand)
                .setDeckSizes(deckSizes)
                .setStashOnDeck(stashOnDeck)
                .setNumCards(numCards)
                .setVp(vp)
                .setPirates(pirates)
                .setVictoryTokens(victoryTokens)
                .setDebtTokens(debtTokens)
                .setGuildsCoinTokens(guildsCoinTokens)
                .setVillagers(villagers)
                .setJourneyToken(journeyToken)
                .setMinusOneCoinToken(minusOneCoinTokenOn)
                .setMinusOneCardToken(minusOneCardTokenOn)
                .setSwampHagAttacks(game.swampHagAttacks(player))
                .setHauntedWoodsAttacks(game.hauntedWoodsAttacks(player))
                .setEnchantressAttacks(!context.enchantressAlreadyAffected && game.enchantressAttacks(player))
                .setGatekeeperAttacks(game.gatekeeperAttacks(player))
                .setCorsairAttacks(!context.silverOrGoldPlayed && game.corsairAttacks(player))
                .setBlockadedCards(arrayListToIntArr(game.getBlockadedCards(player)))
                .setBannedCards(arrayListToIntArr(getBannedPiles(context)))
                .setHasDeluded(hasDeluded)
                .setHasEnvious(hasEnvious)
                .setHasLostInTheWoods(hasLostInTheWoods)
                .setHasMiserable(hasMiserable)
                .setHasTwiceMiserable(hasTwiceMiserable)
                .setDeluded(!context.canBuyActions)
                .setEnvious(context.envious)
                .setHasFlag(hasFlag)
                .setHasHorn(hasHorn)
                .setHasKey(hasKey)
                .setHasLantern(hasLantern)
                .setHasTreasureChest(hasTreasureChest)
                .setCardCostModifier(context.cardCostModifier)
                .setPotions(context.getPotionsForStatus(player))
                .setTavern(cardArrToIntArr(player.getTavern().sort(new Util.CardTavernComparator())))
                .setExile(cardArrToIntArr(player.getExile().sort(new Util.CardExileComparator())))
                .setPrince(cardArrToIntArr(princeStuff.toArray(new Card[princeStuff.size()])))
                .setIsland(cardArrToIntArr(player.getIsland().toArray()))
                // Always this player's own mat, also during the turns of others, as with their deck. It is face down.
                .setVillage(cardArrToIntArr(getNativeVillage().toArray()))
                .setInheritance(player.inheritance == null ? -1 : cardToInt(player.inheritance))
                .setArchive(player.equals(this) ? getSetAsideColumnCardInts(player.archive, Cards.archive) : new int[0]/*face down*/)
                .setCrypt(getSetAsideColumnCardInts(player.crypt, Cards.crypt))
                .setBlackMarket(arrayListToIntArr(player.game.GetBlackMarketPile()))
                .setTrash(arrayListToIntArr(player.game.GetTrashPile()))
                .setEmptyPiles(getEmptyPiles(context.game), Game.numPlayers > 4 ? 4 : 3)
                // Always the human player's own piles, also during the turns of others. Sorted copies, the piles stay as they are.
                .setMyDeck(cardArrToIntArr(deck.sort(new Util.CardHandComparator())))
                .setMyDiscard(cardArrToIntArr(discard.sort(new Util.CardHandComparator())))
                .setAllCards(allCards)
                .setIslands(islands)
                .setTaverns(taverns)
                .setExiles(exiles);
        if (isFinal) {
            gs.setPointsHistory(getPointsHistory());
            setCardsHistory(gs, player);
        }

        for (Card card : game.getCardsInGame(GetCardsInGameOptions.Placeholders, false)) {
            CardPile pile = game.getPile(card);
            Card placeholder = pile.placeholderCard();
            Card topCard = pile.topCard();
            int count = -1; //Don't change count unless it's final game view
            boolean showPlaceHolder = false;
            if (isFinal) {
                topCard = placeholder;
                showPlaceHolder = true;
                count = pile.getCount();
            }
            if (topCard == null) {
                topCard = placeholder; //If pile is empty show placeholder card
                showPlaceHolder = true;
            }

            if (!placeholder.equals(topCard) || showPlaceHolder) {
                gs.addUpdatedCard(cardToInt(placeholder), topCard, topCard.getCost(showPlaceHolder ? null : context), topCard.getDebtCost(showPlaceHolder ? null : context), count); //Don't calculate cost reduction if placeholder card is shown
            }
        }

        Event p = new Event(EType.STATUS)
                .setObject(new EventObject(gs));

        return p;
    }

	private void matchToCardsInPlay(MoveContext context, ArrayList<Card> played, ArrayList<Boolean> playedReal) {
    	if (context.startOfTurn)
    		return;
    	Map<Card, Integer> inPlayCounts = new HashMap<Card, Integer>();
    	for (Card c : context.player.playedCards) {
    		if (!inPlayCounts.containsKey(c)) {
    			inPlayCounts.put(c, 1);
    		} else {
    			inPlayCounts.put(c, inPlayCounts.get(c)+1);
    		}
    	}
    	Map<Card, Integer> playedCounts = new HashMap<Card, Integer>();
    	for (int i = 0; i < played.size(); ++i) {
    		if (!playedReal.get(i))
    			continue;
    		Card c = played.get(i);
    		if (!playedCounts.containsKey(c)) {
    			playedCounts.put(c, 1);
    		} else {
    			playedCounts.put(c, playedCounts.get(c)+1);
    		}
    	}
    	
    	for (Card c : playedCounts.keySet()) {
    		int inPlayCount = (inPlayCounts.containsKey(c) ? inPlayCounts.get(c) : 0);
    		if (playedCounts.get(c) > inPlayCount) {
    			int extras = playedCounts.get(c) - inPlayCount;
    			for (int i = played.size() - 1; extras > 0 && i >= 0; --i) {
    				if (played.get(i).equals(c) && playedReal.get(i)) {
    					playedReal.set(i, false);
    					extras--;
    				}
    			}
    		}
    	}
	}
	
    private int[] getSetAsideColumnCardInts(ArrayList<ArrayList<Card>> setAsideLists, Card containerCard) {
    	ArrayList<Integer> cardInts = new ArrayList<Integer>(); 
		for(ArrayList<Card> setAsideList : setAsideLists) {
			cardInts.add(-cardToInt(containerCard));
			for(Card c : setAsideList) {
				cardInts.add(cardToInt(c));
			}
		}
		int[] result = new int[cardInts.size()];
		int i = 0;
		for (int c : cardInts) {
			result[i++] = c;
		}
		return result;
	}
    
	@Override
    public void newGame(MoveContext context) {
        hasJoinedMonitor = new Object(); // every game needs a different monitor, otherwise we wake up threads that are supposed to be dead.
        context.addGameListener(this);
        setupCardsInPlay(context);
        gameThread = Thread.currentThread();
        record = GameRecord.getCurrent();
        restoring = record != null && record.isContinued();

        // Several people on one device share one table, so their statuses have the players in the same order: the
        // order of the first of them. With only one, the first player is always this one.
        allPlayers = new ArrayList<Player>();
        for (Player player : Game.players) {
            if (player != this && player instanceof RemotePlayer) {
                allPlayers = ((RemotePlayer) player).allPlayers;
                break;
            }
        }
        turnNotes.clear();
        newCards.clear();
        ended = false;
        handLeft = 0;
        achievementChecks = new AchievementChecks(this);
        myPort = connect();
        if (vdomServer != null)
            vdomServer.registerRemotePlayer(this);
        if (myPort == 0)
            quit("Could not create server.");
    }

    public Event sendWithAck(Event tosend, EType resp) throws IOException, NullPointerException {
        Event p;

        for (int i = 0; i < NUM_RETRIES; i++) {
            comm.put_ts(tosend);
            p = comm.get_ts();
            if (p == null)
                throw new IOException();
            else if (p.t == resp)
                return p;
        }

        throw new IOException();
    }

    @Override
    public void sendErrorHandler(Exception e) {
        e.printStackTrace();
        // The connection that failed has already told whoever waits on it, see Comms: sendWithAck gets a null and
        // throws, which we want. Not comm.injectNullReceived(): that can be a new connection by now.
    }

    /** Tells the app about an achievement, without a status: that would change the cards in play, see matchToCardsInPlay() */
    void tellAchieved(String achievement) {
        if (restoring || Game.tested) // the player already has it, or it would be too easy
            return;
        try {
            sendWithAck(new Event(EType.ACHIEVEMENT).setString(achievement), EType.Success);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    void achievement(MoveContext context, String achievement) {
        MoveContext statusContext = curContext == null ? context : curContext;
        if (restoring || Game.tested) { // the player already has it, or it would be too easy
            matchToCardsInPlay(statusContext, playedCardsUi, playedCardsUiNew); // as in fullStatusPacket()
            return;
        }
        Event status = fullStatusPacket(statusContext, curPlayer, false).setString(achievement);
        try {
            sendWithAck(status.setType(EType.ACHIEVEMENT).setString(achievement), EType.Success);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private Event query(MoveContext context, Event tosend, EType resp) {
        Event reply;
        Event status = fullStatusPacket(context, null, false);
        int checksum = GameRecord.getChecksum(status.o.gs, tosend);
        if (restoring) {
            if (record.hasChoices())
                return getRestoredChoice(checksum, resp);
            finishRestoring(context);
            // With the options that were changed last. The checksum stays, it was made before that the first time, too.
            status = fullStatusPacket(context, null, false);
        }
        if (asksForCost(tosend))
            status.o.gs.setBuyCosts(null);
        if (record != null)
            record.setTurn(getTurnCount());
        synchronized (this) {
            asking = true; // a lost connection is opened again here, not by handle()
        }
        try {
            for (int connections = 0; connections < NUM_RETRIES; connections++) {
                if (!hasJoined) {
                    // The seat has opened again after a lost connection: the question waits for the person
                    waitForJoin();
                    stopIfKilled();
                    if (!hasJoined) {
                        quit("Response timed out");
                        throw new ExitException();
                    }
                }
                try {
                    //sendWithAck(fullStatusPacket(context, null, false), EType.Success);
                    comm.put_ts(status);
                    reply = sendWithAck(tosend, resp);
                } catch (IOException e) {
                    reply = null;
                }
                if (reply != null) {
                    if (record != null)
                        record.addChoice(checksum, reply);
                    return reply;
                }

                stopIfKilled();
                reconnect("Could not complete query.");
                waitForJoin();
                stopIfKilled();
                if (!hasJoined) {
                    quit("Response timed out");
                    throw new ExitException();
                }
            }
        } finally {
            asking = false;
        }
        // Never continue the game without an answer, the cards don't expect that
        quit("Could not complete query.");
        throw new ExitException();
    }

    private Event getRestoredChoice(int checksum, EType resp) {
        stopIfKilled();
        Event choice = record.nextChoice(checksum);
        if (choice != null && choice.t == resp)
            return choice;

        // Better no game than a wrong one
        debug("The saved game can't be restored.");
        record.delete();
        comm.put_ts(new Event(EType.CONTINUED).setBoolean(false));
        gameThread = null;
        throw new ExitException();
    }

    /** All saved choices have been made again, so from now on the player decides. */
    /** @param context where the game is now, for the others' tables; null at the end of the game */
    private void finishRestoring(MoveContext context) {
        if (!restoring)
            return;
        record.applyLastOptions();
        // Several people on one device: the game goes on for all of them at the same time
        for (Player player : Game.players) {
            if (player instanceof RemotePlayer && ((RemotePlayer) player).restoring) {
                RemotePlayer person = (RemotePlayer) player;
                person.restoring = false;
                person.whenStarted = System.currentTimeMillis() - record.getPlayTime();
                person.comm.put_ts(new Event(EType.CONTINUED).setBoolean(true));
                // While restoring they only got the log; someone who isn't asked now would see an empty table
                if (context != null && person != this)
                    person.comm.put_ts(person.fullStatusPacket(context, null, false));
            }
        }
    }

    /** The app has said that this person is the only one on their device (HELLO with true) */
    private boolean ownScreen;

    /** @return whether several people play on this device. They all see the log, so nobody's secret cards are in it. */
    private boolean isSharedScreen() {
        if (ownScreen)
            return false; // a network game, where each person has their own phone
        int people = 0;
        for (Player player : Game.players)
            if (player instanceof RemotePlayer)
                people++;
        return people > 1;
    }

    /** While a game is being restored, the app only needs the events for its log. */
    private void sendEvent(Event e) {
        // A seat that has opened again waits for its person, who gets the whole table on joining, see handle()
        if (!hasJoined)
            return;
        e.isOld = restoring;
        comm.put_ts(e);
    }

    /** A player after one of their turns */
    private static class TurnNote {
        final int points;
        /** How many of each card the player had, see getCardCounts(), and how many of them were new since the turn before */
        final int[] cards, gains;

        TurnNote(int points, int[] cards, int[] gains) {
            this.points = points;
            this.cards = cards;
            this.gains = gains;
        }
    }

    /**
     * Only counts points and cards, nothing in the game changes. What comes after a turn without being the player's next
     * one belongs to it: an extra turn, and what the others did before the game was over.
     */
    private void noteTurn(Player player) {
        ArrayList<TurnNote> notes = turnNotes.get(player);
        if (notes == null)
            turnNotes.put(player, notes = new ArrayList<TurnNote>());
        int turn = Math.max(1, player.getTurnCount());
        int[] cards = getCardCounts(player), gains = takeNewCards(player);
        while (notes.size() < turn - 1) {
            TurnNote last = notes.isEmpty() ? null : notes.get(notes.size() - 1);
            notes.add(new TurnNote(last == null ? 0 : last.points, last == null ? new int[cards.length] : last.cards, new int[cards.length]));
        }
        if (notes.size() >= turn)
            addTo(gains, notes.remove(turn - 1).gains);
        for (int i = 0; i < cards.length; i++) {
            boolean bought = cardsInPlay.get(i).is(Type.Event) || cardsInPlay.get(i).is(Type.Project); // not gained
            if (bought || turn > 1) // the first turn starts with cards that aren't new
                gains[i] = Math.max(gains[i], cards[i] - (turn > 1 ? notes.get(turn - 2).cards[i] : 0));
        }
        notes.add(turn - 1, new TurnNote(player.getVPs(), cards, gains));
    }

    /** @return how many of each card the player has, or how many times they have bought an event or a project */
    private int[] getCardCounts(Player player) {
        int[] counts = new int[cardsInPlay.size()];
        for (int i = 0; i < counts.length; i++) {
            Card c = cardsInPlay.get(i);
            if (c.is(Type.Project))
                counts[i] = player.hasProject(c) ? 1 : 0;
            else if (c.is(Type.Event))
                counts[i] = player.eventsBought.containsKey(c) ? player.eventsBought.get(c) : 0;
            else
                counts[i] = player.getMyCardCount(c);
        }
        return counts;
    }

    /** @return how many of each card the player has got since the last call, counted as in getCardCounts() */
    private int[] takeNewCards(Player player) {
        int[] counts = new int[cardsInPlay.size()];
        ArrayList<Card> cards = newCards.remove(player);
        for (int i = 0; cards != null && i < counts.length; i++) {
            Card c = cardsInPlay.get(i);
            if (c.isPlaceholderCard()) {
                for (Card template : game.getPile(c).getTemplateCards())
                    counts[i] += Util.getCardCount(cards, template);
            } else {
                counts[i] = Util.getCardCount(cards, c);
            }
        }
        return counts;
    }

    private static void addTo(int[] sum, int[] numbers) {
        for (int i = 0; i < sum.length; i++)
            sum[i] += numbers[i];
    }

    /** @return the points of every player after each of their turns, in the order of the status */
    private int[][] getPointsHistory() {
        int[][] history = new int[allPlayers.size()][];
        for (int i = 0; i < history.length; i++) {
            ArrayList<TurnNote> notes = turnNotes.get(allPlayers.get(i));
            history[i] = new int[notes == null ? 0 : notes.size()];
            for (int turn = 0; turn < history[i].length; turn++)
                history[i][turn] = notes.get(turn).points;
        }
        return history;
    }

    /** The player's cards after each of their turns */
    private void setCardsHistory(GameStatus gs, Player player) {
        ArrayList<TurnNote> notes = turnNotes.get(player);
        int turns = notes == null ? 0 : notes.size();
        int[][] cards = new int[turns][], gains = new int[turns][];
        for (int turn = 0; turn < turns; turn++) {
            cards[turn] = notes.get(turn).cards;
            gains[turn] = notes.get(turn).gains;
        }
        gs.setCardsHistory(cards, gains);
    }

    /** How long the table stays as it is at the end of a game: the last cards arrive, and everyone sees what was bought */
    private static final int END_PAUSE = 2500;
    /** Whether the game is over and the app waits for END_PAUSE before it shows that */
    private boolean ended;
    /** How many cards of a hand that a player reveals are still to come, see GameEvent.hand */
    private int handLeft;

    private AchievementChecks achievementChecks = new AchievementChecks(this);
    Player curPlayer = null;
    MoveContext curContext = null;
    boolean gameOver = false;

    @Override
    public void gameEvent(GameEvent event) {
        super.gameEvent(event);
        reopenIfLost();

        MoveContext context = event.getContext();

        if (event.getType() == EventType.CardObtained && event.getPlayer() != null && event.getCard() != null) {
            if (newCards.get(event.getPlayer()) == null)
                newCards.put(event.getPlayer(), new ArrayList<Card>());
            newCards.get(event.getPlayer()).add(event.getCard());
        } else if (event.getType() == EventType.TurnEnd && event.getPlayer() != null) {
            noteTurn(event.getPlayer());
        }

        if (event.getType() == EventType.GameOver) {
            if (!ended) {
                for (Player player : allPlayers)
                    noteTurn(player);
            }
            finishRestoring(null);
            if (record != null)
                record.delete();
            record = null;
        }

        // First we check for achievements
        achievementChecks.check(event);

        // Now we set up some variables that we need to send an event.
        boolean sendEvent = true;
        String playerName = "";
        boolean playerNameIncluded = false;
        if (event.getPlayer() != null && event.getPlayer().getPlayerName() != null) {
            playerName += event.getPlayer().getPlayerName() + ": ";
            playerNameIncluded = true;
        }
        boolean newTurn = false;
        boolean isFinal = false;
        Card[] cards = null;
        String playerInt = "" + allPlayers.indexOf(event.getPlayer());

        // Because we push all construction of strings to the client that talks to RemotePlayer, we
        // create the "extras" object that gives the client enough information to know what exactly
        // the event is.  This part of the "extras" object applies to all event types.
        List<Object> extras = new ArrayList<Object>();
        if (event.getPlayer().isPossessed() || event.getPlayer().isControlled()) {
            extras.add(event.getPlayer().controlPlayer.getPlayerName());
        } else {
            extras.add(null);
        }
        if (event.getAttackedPlayer() != null) {
            extras.add(event.getAttackedPlayer().getPlayerName());
        } else {
            extras.add(null);
        }
        if (context != null && context.getMessage() != null) {
            extras.add(context.getMessage());
        } else {
            extras.add(null);
        }


        // Now check for event-type-specific things that we should do.
        if (event.getType() == EventType.VictoryPoints) {
                sendEvent = false;
        } else if (event.getType() == EventType.GameStarting) {
            if (event.getPlayer() == this) {
                waitForJoin();
                stopIfKilled();
                if (!hasJoined)
                    quit("Join timed out");
            }
            whenStarted = System.currentTimeMillis();
            clearPlayedCards();
            gameOver = false;

            // Only send the event if its the first game starting, which doesn't include the player
            // name, so that the "Chance for plat/colony" shows up only once and so that only one
            // GameStarting event gets shown in the status area.
            if (playerNameIncluded) {
                sendEvent = false;
            }
        } else if (event.getType() == EventType.TurnBegin) {
            curPlayer = event.getPlayer();
            curContext = context;
            newTurn = true;
            clearPlayedCards();
            extras.add(game.swampHagAttacks(event.getPlayer()));
            extras.add(game.hauntedWoodsAttacks(event.getPlayer()));
            extras.add(game.enchantressAttacks(event.getPlayer()));
            extras.add(game.corsairAttacks(event.getPlayer()));
            extras.add(game.getBlockadedCards(event.getPlayer()));
        } else if (event.getType() == EventType.TurnEnd) {
            clearPlayedCards();
            
            int islandSize = event.player.island.size();
            extras.add(islandSize);
            int nativeVillageSize = event.player.nativeVillage.size();
            extras.add(nativeVillageSize);
        } else if (isPlayersTurn(event) && event.getType() == EventType.PlayingCard || 
        		event.getType() == EventType.PlayingDurationAction || 
        		event.getType() == EventType.CallingCard || 
        		event.getType() == EventType.CardInPlay ||
                event.getType() == EventType.UsedWay) {
            playedCardsUiCoins.add(getCoinsNow(event.getCard(), event.getPlayer(), true)); // depends on those before it
            playedCardsUi.add(event.getCard());
            playedCardsUiNew.add(event.newCard);
        } else if (event.getType() == EventType.GameOver) {
            curPlayer = event.getPlayer();
            curContext = context;
            isFinal = true;
            newTurn = true;
            Map<Object, Integer> counts = curPlayer.getVictoryCardCounts();
            extras.add(curPlayer.getPlayerName());
            extras.add(counts);
            extras.add(curPlayer.getVictoryPointTotals(counts));
            extras.add(curPlayer.getVictoryTokensTotals());
            long duration = System.currentTimeMillis() - whenStarted;
            extras.add(duration);
            if (!event.getContext().cardsSpecifiedOnStartup()) {
                extras.add(event.getContext().getGameType());
            } else {
                extras.add(null);
            }
        } else if (event.getType() == EventType.CantBuy) {
            cards = context.getCantBuy().toArray(new Card[0]);
        } else if (event.getType() == EventType.DebtTokensObtained || 
        		event.getType() == EventType.DebtTokensPaidOff ||
        		event.getType() == EventType.DebtTokensPutOnPile ||
                event.getType() == EventType.DebtTokensTakenFromPile ||
        		event.getType() == EventType.VPTokensObtained ||
        		event.getType() == EventType.VPTokensPutOnPile ||
        		event.getType() == EventType.VPTokensTakenFromPile ||
        		event.getType() == EventType.MountainPassBid ||
    			event.getType() == EventType.GuildsTokenObtained || 
    			event.getType() == EventType.GuildsTokenSpend ||
        		event.getType() == EventType.VillagersTokensObtained || 
        		event.getType() == EventType.VillagerSpend || 
        		event.getType() == EventType.SinisterPlotAdd ||
        		event.getType() == EventType.SinisterPlotRemove) {
        	extras.add(event.getAmount());
        } else if (event.getType() == EventType.TravellerExchanged || 
        		event.getType() == EventType.CardSetAside ||
        		event.getType() == EventType.CardExiled || 
        		event.getType() == EventType.CardSetAsidePrivate) {
            extras.add(event.responsible);
        } else if (event.otherPlayer != null) {
            extras.add(event.otherPlayer.getPlayerName());
        } else if (event.getType() == EventType.MountainPassWinner) {
        	extras.add(event.getAmount());
        	if (event.getPlayer() != null) {
        		playerName = event.getPlayer().getPlayerName();
        	}
        } else if (event.getType() == EventType.Status) {
            String coin = "" + context.getCoinAvailableForBuy();
            if(context.potions > 0)
                coin += "p";
            coin = "(" + coin + ")"; // <" + String.valueOf(event.player.discard.size()) + ">";
            extras.add("" + context.getActionsLeft());
            extras.add("" + context.getBuysLeft());
            extras.add(coin);
        }
        
        // During Possession, whoever plays the turn for a player knows what that player knows
        boolean sendCard = !event.isCardPrivate()
                || event.getPlayer() != null && (event.getPlayer() == this || event.getPlayer().controlPlayer == this) && !isSharedScreen();
        // We need to wait until this point to actually create the event, because the logic above
        // modified some of these variables.
        MoveContext statusContext = curContext == null ? context : curContext;
        Event status = (restoring ? logPacket(statusContext, curPlayer) : fullStatusPacket(statusContext, curPlayer, isFinal))
                .setGameEventType(event.getType())
                .setInteger(allPlayers.indexOf(event.getPlayer()))
                .setString(playerName)
                .setCard(sendCard ? event.getCard() : null)
                .setBoolean(newTurn);
        status.o.os = extras.toArray();
        status.o.cs = cards;

        // Now we actually send the event.
        if (event.getPlayer() != null) {
            boolean isPerson = event.getPlayer() instanceof RemotePlayer;
            // The next hand means that the turn is over: the cards in play are greyed out and then go
            if (event.getType() == EventType.NewHand && !isPerson && Game.turnPause > 0 && !restoring && hasJoined)
                comm.put_ts(new Event(EType.SLEEP).setInteger(Game.turnPause));
            // The app says that the game is over. Then come the scores of all players, all at once.
            if (event.getType() == EventType.GameOver && !ended && !restoring && hasJoined) {
                comm.put_ts(new Event(EType.GAMEENDS));
                comm.put_ts(new Event(EType.SLEEP).setInteger(END_PAUSE));
            }
            ended |= event.getType() == EventType.GameOver;
            switch (event.getType()) {
                case CardObtained:
                    if (event.otherPlayer != null) {
                        sendEvent(status); // passed from hand to hand, not gained
                        break;
                    }
                    sendEvent(status.setType(EType.CARDOBTAINED).setString(playerInt).setInteger(cardToInt(event.getCard())));

                    break;
                case CardTrashed:
                    sendEvent(status.setType(EType.CARDTRASHED).setString(playerInt).setInteger(cardToInt(event.getCard())));

                    break;
                case CardRevealed:
                    if (event.hand != null) {
                        status.o.is = cardArrToIntArr(event.hand);
                        handLeft = Math.max(handLeft, event.hand.length) - 1;
                    }
                    sendEvent(status.setType(EType.CARDREVEALED).setString(playerInt).setInteger(cardToInt(event.getCard())));

                    break;
                case PlayerDefended:
                    sendEvent(status);
                    //comm.put_ts(status.setType(EType.CARDREVEALED).setString(playerInt).setInteger(cardToInt(event.getCard()))); /*causes error*/

                    break;
                default:
                    if(sendEvent)
                        sendEvent(status);
            }
            if (!restoring && hasJoined && !ended && handLeft <= 0) // a hand is shown all at once
                // What people do on this device needs no time to follow, they have just done it
                comm.put_ts(new Event(EType.SLEEP).setInteger(isPerson ? 100 : Game.pace));
        }
    }

    private void clearPlayedCards() {
        playedCardsUi.clear();
        playedCardsUiNew.clear();
        playedCardsUiCoins.clear();
    }

    private boolean isPlayersTurn(GameEvent event) {
		return event.context.game.getCurrentPlayer().equals(event.player);
	}


    @Override
    public String getPlayerName() {
        return name;
    }

    @Override
    public String getPlayerName(boolean maskName) {
        return getPlayerName();
    }

    @Override
    protected Card[] pickCards(MoveContext context, SelectCardOptions sco, int count, boolean exact) {
        if (sco.allowedCards.size() == 0)
            return null;

        Event p = new Event(EType.GETCARD)
                .setInteger(count)
                .setBoolean(exact)
                .setObject(new EventObject(sco));

        p = query(context, p, EType.CARD);
        if (p == null)
            return null;
        else if (p.i == 0)
            return null;
        else if (p.i == 1 && p.o.is[0] == -1)
            // Hack to notify that "All" was selected
            return new Card[0];
        else
            return intArrToCardArr(p.o.is);
    }

    // If I were designing this from scratch, I may have picked an API that treated this
    // selectBoolean method and the selectOption method the same.  But I'm not designing this from
    // scratch, I'm just trying to cut the strings out of an existing API while minimizing my
    // effort, so we get something that's a little bit disjointed.  Oh well...

    @Override
    public boolean selectBoolean(MoveContext context, Card cardResponsible, Object[] extras) {
        Event p = new Event(EType.GETBOOLEAN)
                .setCard(cardResponsible)
                .setObject(new EventObject(extras));
        p = query(context, p, EType.BOOLEAN);
        if (p == null)
            return false;
        else
            return p.b;
    }

    @Override
    public int selectOption(MoveContext context, Card card, Object[] options) {
        return selectOption(context, card, options, null);
    }

    @Override
    protected int selectOption(MoveContext context, Card card, Object[] options, int[] counts) {
        /* choose from options */
        if (options.length == 1) {
            return 0;
        }

        Event p = new Event(EType.GETOPTION)
                .setCard(card)
                .setObject(new EventObject(options).setCounts(counts));
        p = query(context, p, EType.OPTION);
        if (p == null)
            return -1;
        else
            return p.i;
    }

    @Override
    protected int[] orderCards(MoveContext context, int[] cards) {
        if(cards != null && cards.length == 1) {
            return new int[]{ 0 };
        }

        Event p = new Event(EType.ORDERCARDS)
                .setObject(new EventObject(cards));

        p = query(context, p, EType.CARDORDER);
        if (p == null)
            return null;
        else
            return p.o.is;
    }

    @Override
    protected int[] arrangeCards(MoveContext context, Card cardResponsible, int[] cards) {
        // Games that were saved by an older version have one choice per card
        if (restoring && record.hasChoices() && record.getNextType() != EType.CARDARRANGEMENT)
            return null;

        Event p = new Event(EType.ARRANGECARDS)
                .setCard(cardResponsible)
                .setObject(new EventObject(cards));
        return query(context, p, EType.CARDARRANGEMENT).o.is;
    }

    @Override
    public boolean handle(Event e) {
//        if (e.t == EType.CARDRANKING) {
//            /*TODO frr*/
//            //Goal: Sort cards by names in foreign language
//            //MyCard[] cardranking = e.o.ng.cards;
//        }
        if (e.t == EType.HELLO) {
            name = (e.s == "" ? "Remote player" : e.s);
            ownScreen = e.b;
            debug("Name set: " + name);
            String[] players = new String[allPlayers.size()];
            for (Player p : allPlayers)
                players[allPlayers.indexOf(p)] = p.getPlayerName();

            //	try {
            NewGame newGame = new NewGame(myCardsInPlay, players, druidBoons, wayOfTheMouseCard);
            newGame.preset = preset;
            comm.put_ts(new Event(EType.NEWGAME).setObject(new EventObject(newGame)));
            sendTableAfterJoin(); // before a question that waits for this join goes on, see query()
            playerJoined();
            //	} catch (Exception e1) {
            // TODO:Because put_ts is asynchronous, this will not work the way it was intended. Is that bad?
            // Probably not; if the connection is lost right after receiving a HELLO, we will notice soon enough.
            // Maybe we should implement synchronous sending though.
            //		debug("Could not send NEWGAME -- ignoring, but not setting hasJoined");
            //	}
            return true;
        }
        if (e.t == EType.DISCONNECT && !asking) {
            // Someone on another phone has lost the connection: the seat opens again at once, so that they can come
            // back without waiting for the next event of the game, see reopenIfLost(). Once this connection has ended.
            Thread reopen = new Thread(() -> {
                try {
                    Thread.sleep(200);
                } catch (InterruptedException ignored) {
                }
                synchronized (RemotePlayer.this) { // not while query() starts asking
                    if (!asking)
                        reopenIfLost();
                }
            }, "Reopen seat");
            reopen.setDaemon(true);
            reopen.start();
        }
        return false;
    }

    private int connect() {
        int port = 0;
        hasJoined = false;
        for (int connections = 0; connections < NUM_RETRIES; connections++) {
            try {
                comm = new Comms(this, nextPort++);
                port = comm.getPort();
                System.out.println("Remote player now listening on port " + port);
                return port;
            } catch (IOException e) {
                // comm = null; // can cause NullPointerExceptions in different threads
                e.printStackTrace();
                debug ("Could not open a server for remote player... attempt " + (connections + 1));
            }
        }
        return port;
    }
    private void disconnect() {
        if (comm != null)
            comm.stop();
        // comm = null; // can cause NullPointerExceptions in different threads
        hasJoined = false;
        myPort = 0;
    }
    /**
     * A person on another phone can lose the connection during the others' turns. Their seat opens again at once, on a
     * new port, so that they can come back and follow the game before their next question. Not while a saved game is
     * restored: that has no connection yet.
     */
    /**
     * Someone who joins a running game, such as again after losing the connection, sees the table at once, not only at
     * the next event. Only while the game waits for a person's answer, so that nothing changes meanwhile; otherwise
     * the next event comes right away.
     */
    private void sendTableAfterJoin() {
        if (restoring || curContext == null || gameOver || !gameWaits())
            return;
        try {
            comm.put_ts(fullStatusPacket(curContext, curPlayer, false));
        } catch (RuntimeException e) {
            debug("No table after joining: " + e);
        }
    }

    /** @return whether the game waits for a person's answer, see query() */
    private static boolean gameWaits() {
        for (Player player : Game.players) {
            if (player instanceof RemotePlayer && ((RemotePlayer) player).asking)
                return true;
        }
        return false;
    }

    /** A question being asked, see query(): it opens a lost connection again itself */
    private volatile boolean asking;

    private synchronized void reopenIfLost() {
        if (restoring || killed || !hasJoined || comm == null || !comm.isDone())
            return;
        debug("Connection lost, opening the seat again");
        disconnect();
        myPort = connect();
    }

    private void reconnect(String s) {
        if (vdomServer != null) {
            // TODO reconnect
            debug("Reconnecting... " + s);
            disconnect();
            myPort = connect();
            if (myPort == 0)
                quit(s + "; Could not recreate server");
        } else {
            quit(s);
        }
    }

    public void sendQuit() {
        // There was a string being sent here with QUIT, but it was ignored on the receiving side,
        // so I got rid of it to remove a dependency on ui/Strings.java.
        comm.put_ts(new Event(EType.QUIT));
        disconnect();
    }


    private void quit(String s) {
        debug("!!! Quitting: " + s + " !!!");
        stopIfKilled(); // otherwise this would end the next game, which may have started already
        if (vdomServer != null)
            vdomServer.endGame();
        else
            die();
    }

    private void die() {
        if (gameThread == null) {
            debug("die() called, but game thread already dead.");
            kill_game();
            return;
        }
        if (Thread.currentThread() == gameThread) {
            gameThread = null;
            throw new ExitException();
        } else {
            debug("die() called from outside vdom-thread");
            if (dieTries > 4) {
                debug("Could not kill vdom-thread");
                return;
            }
            dieTries++;
            kill_game();
        }
    }

    public void kill_game() {
        // Make main-thread throw an ExitException.
        killed = true;
        playerJoined(); // Hack: Need thread to wake up
        if (comm != null) {
            comm.stop();
        } else {
            try
            {
                Thread.sleep(500); // HACK: wait for comm to be created
            } catch (InterruptedException e) { }
            if (comm != null) {
                comm.stop();
            } else {
                debug("Could not kill vdom thread");
            }
        }
    }
}
