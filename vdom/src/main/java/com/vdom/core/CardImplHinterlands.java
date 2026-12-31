package com.vdom.core;

import java.util.ArrayList;
import java.util.List;

import com.vdom.api.Card;
import com.vdom.core.Player.SpiceMerchantOption;

public class CardImplHinterlands extends CardImpl {
	private static final long serialVersionUID = 1L;

	public CardImplHinterlands(CardImpl.Builder builder) {
		super(builder);
	}

	protected CardImplHinterlands() { }

	@Override
    public void followInstructions(Game game, MoveContext context, Card responsible, Player currentPlayer, boolean isThronedEffect, PlayContext playContext) {
        super.followInstructions(game, context, responsible, currentPlayer, isThronedEffect, playContext);
		switch(getKind()) {
		case Berserker:
            berserker(game, context, currentPlayer);
            break;
		case Cartographer:
            cartographer(game, context, currentPlayer);
            break;
		case Cauldron:
            context.cauldronAttacks.add(attackedPlayers(game, context, currentPlayer));
            break;
		case Crossroads:
            crossroads(game, context, currentPlayer, playContext);
            break;
		case Develop:
            develop(context, currentPlayer);
            break;
		case Duchess:
            duchess(game, context);
            break;
		case DuchessChanged:
            duchessLook(game, currentPlayer, context);
            break;
		case Embassy:
            embassy(context, currentPlayer);
            break;
		case FoolsGold:
			foolsGold(context);
			break;
		case GuardDog:
            if (currentPlayer.hand.size() <= 5) {
                game.drawToHand(context, this, 2, playContext);
                game.drawToHand(context, this, 1, playContext);
            }
            break;
		case Haggler:
            context.hagglersPlayed++;
            break;
		case Highway:
            if (!Game.savedBefore132)
                context.cardCostModifier -= 1;
            break;
		case IllGottenGains:
			illGottenGains(context, currentPlayer);
			break;
		case Inn:
            inn(context, currentPlayer);
            break;
		case JackofAllTrades:
            jackOfAllTrades(game, context, currentPlayer);
            break;
		case Mandarin:
		case MandarinChanged:
            mandarin(context, currentPlayer);
            break;
        case Margrave:
        case MargraveChanged:
            margrave(game, context, currentPlayer);
            break;
        case NobleBrigand:
            nobleBrigandAttack(context, true);
            break;
        case NobleBrigandChanged:
            nobleBrigandChangedAttack(context, attackedPlayers(context.game, context, currentPlayer));
            break;
        case Oasis:
        	oasis(context, currentPlayer);
        	break;
        case Oracle:
            oracle(game, context, currentPlayer, playContext);
            break;
        case OracleChanged:
            oracleChanged(game, context, currentPlayer, playContext);
            break;
		case Scheme:
            context.schemesPlayed++;
            break;
		case Souk:
            for (int i = currentPlayer.hand.size(); i > 0; i--)
                context.addCoins(-1);
            break;
		case SpiceMerchant:
            spiceMerchant(game, context, currentPlayer, playContext);
            break;
        case Stables:
            stables(game, context, currentPlayer, playContext);
            break;
        case Trader:
            trader(context, currentPlayer);
            break;
        case Weaver:
            weaver(context, currentPlayer);
            break;
        case Wheelwright:
            wheelwright(context, currentPlayer);
            break;
        case WitchsHut:
            witchsHut(game, context, currentPlayer);
            break;
		default:
			break;
		}
	}
	
	@Override
    public void isBuying(MoveContext context) {
		super.isBuying(context);
        switch (this.getKind()) {
            case NobleBrigand:
                nobleBrigandAttack(context, false);
                break;
            case Farmland:
                if (Game.savedBefore132)
                    farmland(context);
                break;
            default:
                break;
        }
    }

    /** When you gain this, trash a card from your hand and gain a non-Farmland card costing exactly 2 more. In games saved before version 13.2b, it's done when buying, and may gain a Farmland. */
    void farmland(MoveContext context) {
        Player player = context.getPlayer();
        if(player.getHand().size() > 0) {
            Card cardToTrash = player.controlPlayer.farmland_cardToTrash(context);

            if (cardToTrash == null) {
                Util.playerError(player, "Farmland did not return a card to trash, trashing random card.");
                cardToTrash = Util.randomCard(player.hand);
            }

            int cost = -1;
            int debt = 0;
            boolean potion = false;
            for (int i = 0; i < player.hand.size(); i++) {
                Card playersCard = player.hand.get(i);
                if (playersCard.equals(cardToTrash)) {
                    cost = playersCard.getCost(context);
                    debt = playersCard.getDebtCost(context);
                    potion = playersCard.costPotion();
                    playersCard = player.hand.get(i);

                    player.trashFromHand(playersCard, this, context);
                    break;
                }
            }

            if (cost == -1) {
                Util.playerError(player, "Farmland returned invalid card, ignoring.");
            } else {
                cost += 2;

                boolean validCard = false;
                
                for(Card c : context.getCardsInGame(GetCardsInGameOptions.TopOfPiles, true)) {
                    if(Cards.isSupplyCard(c) && c.getCost(context) == cost && c.costPotion() == potion && context.isCardOnTop(c)
                            && (Game.savedBefore132 || !c.equals(Cards.farmland) && c.getDebtCost(context) == debt)) {
                        validCard = true;
                        break;
                    }
                }

                if(validCard) {
                    Card card = player.controlPlayer.farmland_cardToObtain(context, cost, debt, potion);
                    if (card != null) {
                        // check cost
                        if (card.getCost(context) != cost || card.getDebtCost(context) != debt || card.costPotion() != potion
                                || !Game.savedBefore132 && card.equals(Cards.farmland)) {
                            Util.playerError(player, "Farmland card to obtain returned an invalid card, ignoring.");
                        } else {
                            if(player.gainNewCard(card, this, context) == null) {
                                Util.playerError(player, "Farmland new card is invalid, ignoring.");
                            }
                        }
                    }
                    else {
                        //TODO: handle...
                    }
                }
            }
        }
    }
	
	private void cartographer(Game game, MoveContext context, Player currentPlayer) {
        ArrayList<Card> topOfTheDeck = new ArrayList<Card>();
        for (int i = 0; i < 4; i++) {
            Card card = game.draw(context, Cards.cartographer, 4 - i);
            if (card != null) {
                topOfTheDeck.add(card);
            }
        }

        if (topOfTheDeck.size() > 0) {
            Card[] cardsToDiscard = currentPlayer.controlPlayer.cartographer_cardsFromTopOfDeckToDiscard(context, topOfTheDeck.toArray(new Card[topOfTheDeck.size()]));
            if(cardsToDiscard != null) {
                for(Card toDiscard : cardsToDiscard) {
                    if(topOfTheDeck.contains(toDiscard)) {
                        toDiscard = Util.takeCard(topOfTheDeck, toDiscard);
                        currentPlayer.discard(toDiscard, this, context);
                    }
                    else {
                        Util.playerError(currentPlayer, "Cartographer returned invalid card to discard, ignoring");
                    }
                }
            }
            if (topOfTheDeck.size() > 0) {
                Card[] order;

                if(topOfTheDeck.size() == 1) {
                    order = topOfTheDeck.toArray(new Card[topOfTheDeck.size()]);
                }
                else {
                    order = currentPlayer.controlPlayer.cartographer_cardOrder(context, topOfTheDeck.toArray(new Card[topOfTheDeck.size()]));
                    // Check that they returned the right cards
                    boolean bad = false;

                    if (order == null) {
                        bad = true;
                    } else {
                        ArrayList<Card> copy = new ArrayList<Card>();
                        for (Card card : topOfTheDeck) {
                            copy.add(card);
                        }

                        for (Card card : order) {
                            if (!copy.remove(card)) {
                                bad = true;
                                break;
                            }
                        }

                        if (!copy.isEmpty()) {
                            bad = true;
                        }
                    }

                    if (bad) {
                        Util.playerError(currentPlayer, "Cartographer order cards error, ignoring.");
                        order = topOfTheDeck.toArray(new Card[topOfTheDeck.size()]);
                    }
                }

                // Put the cards back on the deck
                for (int i = order.length - 1; i >= 0; i--) {
                    currentPlayer.putOnTopOfDeck(order[i]);
                }
            }
        }
    }
	
	private void crossroads(Game game, MoveContext context, Player currentPlayer, PlayContext playContext) {
        int victoryCards = 0;
        currentPlayer.revealHand(this, context);
        for(Card c : currentPlayer.getHand()) {
            if(c.is(Type.Victory, currentPlayer)) {
                victoryCards++;
            }
        }

        for(int i=0; i < victoryCards; i++) {
            game.drawToHand(context, this, victoryCards - i, playContext);
        }

        context.crossroadsPlayed += 1;
        if (context.crossroadsPlayed <= 1) {
            context.addActions(3, this);
        }
    }
	
	private void develop(MoveContext context, Player currentPlayer) {
        if(currentPlayer.hand.size() > 0) {
            Card cardToTrash = currentPlayer.controlPlayer.develop_cardToTrash(context);

            if(!currentPlayer.hand.contains(cardToTrash)) {
                Util.playerError(currentPlayer, "Returned an invalid card to trash with Develop, picking one for you.");
                cardToTrash = currentPlayer.hand.get(0);
            }

            int trashedCardCost = cardToTrash.getCost(context);
            int trashedCardDebt = cardToTrash.getDebtCost(context);
            boolean trashedCardPotion = cardToTrash.costPotion();

            Card lowCardToGain = null;
            Card highCardToGain = null;

            if(context.isNewCardAvailable(trashedCardCost - 1, trashedCardDebt, trashedCardPotion)) {
                lowCardToGain = currentPlayer.controlPlayer.develop_lowCardToGain(context, trashedCardCost - 1, trashedCardDebt, trashedCardPotion);
                if (lowCardToGain == null) {
                    lowCardToGain = Util.randomCard(context.getAvailableCards(trashedCardCost - 1, trashedCardPotion));
                }
            }

            if(context.isNewCardAvailable(trashedCardCost + 1, trashedCardDebt, trashedCardPotion)) {
                highCardToGain = currentPlayer.controlPlayer.develop_highCardToGain(context, trashedCardCost + 1, trashedCardDebt, trashedCardPotion);
                if (highCardToGain == null) {
                    highCardToGain = Util.randomCard(context.getAvailableCards(trashedCardCost + 1, trashedCardPotion));
                }
            }

            ArrayList<Card> cards = new ArrayList<Card>();

            if(lowCardToGain != null) {
                cards.add(lowCardToGain);
            }

            if(highCardToGain != null) {
                cards.add(highCardToGain);
            }

            Card[] cardsToGain = null;
            if(cards.size() > 0) {
                cardsToGain = cards.toArray(new Card[cards.size()]);
                if(cards.size() > 1) {
                    cardsToGain = currentPlayer.controlPlayer.develop_orderCards(context, cardsToGain);
                }
            }
            if(cardsToGain == null) {
                cardsToGain = new Card[0];
            }

            currentPlayer.trashFromHand(cardToTrash, this, context);

            boolean bad = false;

            // Only cards with the same Debt and Potion cost count, as when the cards were asked for above
            if(cardsToGain.length == 0) {
                bad = context.isNewCardAvailable(trashedCardCost - 1, trashedCardDebt, trashedCardPotion)
                        || context.isNewCardAvailable(trashedCardCost + 1, trashedCardDebt, trashedCardPotion);
            }
            else if(cardsToGain.length == 1) {
                if(cardsToGain[0].getCost(context) != trashedCardCost -1 && cardsToGain[0].getCost(context) != trashedCardCost + 1) {
                    bad = true;
                }
                else {
                    int costToCheck;
                    if(cardsToGain[0].getCost(context) == trashedCardCost - 1) {
                        costToCheck = trashedCardCost + 1;
                    }
                    else {
                        costToCheck = trashedCardCost - 1;
                    }

                    if (context.isNewCardAvailable(costToCheck, trashedCardDebt, trashedCardPotion)) {
                        bad = true;
                    }
                }
            }
            else if(cardsToGain.length == 2) {
                Card lowCard = (cardsToGain[0].getCost(context) <= cardsToGain[1].getCost(context))?cardsToGain[0]:cardsToGain[1];
                Card highCard = (cardsToGain[0].getCost(context) > cardsToGain[1].getCost(context))?cardsToGain[0]:cardsToGain[1];
                if(lowCard.getCost(context) != trashedCardCost -1 && highCard.getCost(context) != trashedCardCost + 1) {
                    bad = true;
                }
            }
            else {
                bad = true;
            }

            for(Card c : cardsToGain) {
                if(!Cards.isSupplyCard(c) || !context.isCardOnTop(c)) {
                    bad = true;
                }
            }

            if(bad) {
                //TODO: should just gain random cards, if there are any valid ones
                Util.playerError(currentPlayer, "Returned invalid cards to gain with Develop, doing nothing.");
            }
            else {
                for (int i = cardsToGain.length - 1; i >= 0; i--) {
                    Card c = cardsToGain[i];
                    currentPlayer.gainNewCard(c, this, context);
                }
            }
        }
    }
	
	private void duchess(Game game, MoveContext context) {
        for (Player targetPlayer : game.getPlayersInTurnOrder()) {
        	duchessLook(game, targetPlayer, new MoveContext(context, game, targetPlayer));
        }
    }

	private void duchessLook(Game game, Player player, MoveContext context) {
        Card c = game.draw(context, Cards.duchess, 1);
        if(c != null) {
            boolean discard = player.controlPlayer.duchess_shouldDiscardCardFromTopOfDeck(context, c);
            if(discard) {
                player.discard(c, this, context);
            } else {
                player.putOnTopOfDeck(c);
            }
        }
    }

	private void embassy(MoveContext context, Player currentPlayer) {
        if (currentPlayer.hand.size() == 0) {
            return;
        }

        Card[] cards;
        if (currentPlayer.hand.size() > 3) {
            cards = currentPlayer.controlPlayer.embassy_cardsToDiscard(context);
        } else {
            cards = currentPlayer.getHand().toArray();
        }
        boolean bad = false;
        if (cards == null) {
            bad = true;
        } else if (cards.length > 3) {
            bad = true;
        } else {
            ArrayList<Card> handCopy = Util.copy(currentPlayer.hand);
            for (Card card : cards) {
                if (!handCopy.remove(card)) {
                    bad = true;
                    break;
                }
            }
        }

        if (bad) {
            Util.playerError(currentPlayer, "Embassy discard error, discarding first 3 cards.");
            cards = new Card[3];

            for (int i = 0; i < cards.length; i++) {
                cards[i] = currentPlayer.hand.get(i);
            }
        }

        for (int i = 0; i < cards.length; i++) {
            cards[i] = currentPlayer.hand.take(cards[i]);
            currentPlayer.reveal(cards[i], this, context);
            currentPlayer.discard(cards[i], this, context);
        }
    }
	
	protected void foolsGold(MoveContext context) {
        context.foolsGoldPlayed++;
        if (context.foolsGoldPlayed > 1) {
            context.addCoins(3);
        }
    }
	
	private void illGottenGains(MoveContext context, Player player) {
        if (context.getCardsLeftInPile(Cards.copper) > 0) {
            if (player.controlPlayer.illGottenGains_gainCopper(context)) {
                player.gainNewCard(Cards.copper, this, context);
            }
        }
    }
	
    private void inn(MoveContext context, Player currentPlayer) {
        Card[] cards;
        if (currentPlayer.hand.size() > 2) {
            cards = currentPlayer.controlPlayer.inn_cardsToDiscard(context);
        } else {
            cards = currentPlayer.getHand().toArray();
        }
        boolean bad = false;
        if (cards == null) {
            bad = true;
        } else if (cards.length > 2) {
            bad = true;
        } else {
            ArrayList<Card> handCopy = Util.copy(currentPlayer.hand);
            for (Card card : cards) {
                if (!handCopy.remove(card)) {
                    bad = true;
                    break;
                }
            }
        }

        if (bad) {
            Util.playerError(currentPlayer, "Inn discard error, discarding first 2 cards.");
            cards = new Card[2];

            for (int i = 0; i < cards.length; i++) {
                cards[i] = currentPlayer.hand.get(i);
            }
        }

        for (int i = 0; i < cards.length; i++) {
            cards[i] = currentPlayer.hand.take(cards[i]);
            currentPlayer.reveal(cards[i], this, context);
            currentPlayer.discard(cards[i], this, context);
        }
    }
    
    private void jackOfAllTrades(Game game, MoveContext context, Player currentPlayer) {
        currentPlayer.gainNewCard(Cards.silver, this, context);

        Card c = game.draw(context, Cards.jackOfAllTrades, 1);
        if(c != null) {
            boolean discard = currentPlayer.controlPlayer.jackOfAllTrades_shouldDiscardCardFromTopOfDeck(context, c);
            if(discard) {
                currentPlayer.discard(c, this, context);
            } else {
                currentPlayer.putOnTopOfDeck(c);
            }
        }

        int cardsToDraw = 5 - currentPlayer.hand.size();
        if (cardsToDraw > 0 && currentPlayer.getMinusOneCardToken()) {
        	game.drawToHand(context, this, -1, new PlayContext());
        }
        for (int i = 0; i < cardsToDraw; ++i) {
        	if(!game.drawToHand(context, this, cardsToDraw - i, new PlayContext())) {
                break;
            }
        }
        
        Card cardToTrash = currentPlayer.controlPlayer.jackOfAllTrades_nonTreasureToTrash(context);
        if(cardToTrash != null) {
            if(!currentPlayer.hand.contains(cardToTrash) || cardToTrash.is(Type.Treasure, currentPlayer, context)) {
                Util.playerError(currentPlayer, "Jack of All Trades returned invalid card to trash from hand, ignoring.");
            }
            else {
                currentPlayer.trashFromHand(cardToTrash, this, context);
            }
        }
    }

    private void mandarin(MoveContext context, Player currentPlayer) {
        if(currentPlayer.hand.size() > 0) {
            Card toTopOfDeck = currentPlayer.controlPlayer.mandarin_cardToReplace(context);

            if (toTopOfDeck == null) {
                Util.playerError(currentPlayer, "No card selected for Mandarin, returning random card to the top of the deck.");
                toTopOfDeck = Util.randomCard(currentPlayer.hand);
            }

            toTopOfDeck = currentPlayer.hand.take(toTopOfDeck);
            currentPlayer.putOnTopOfDeckSecretly(toTopOfDeck, context);
        }
    }

    private void margrave(Game game, MoveContext context, Player currentPlayer) {
        for (Player player : game.getPlayersInTurnOrder()) {
            if (player != currentPlayer && !Util.isDefendedFromAttack(game, player, this)) {
                player.attacked(this, context);
                MoveContext playerContext = new MoveContext(game, player);
                playerContext.attackedPlayer = player;
                // Uses "draw" instead of "+Card"
                game.drawToHand(playerContext, this, 1, new PlayContext());

                int keepCardCount = 3;
                if (player.hand.size() > keepCardCount) {
                    Card[] cardsToKeep = player.controlPlayer.margrave_attack_cardsToKeep(playerContext);
                    player.discardRemainingCardsFromHand(playerContext, cardsToKeep, this, keepCardCount);
                }
            }
        }
    }
    
    private void nobleBrigandAttack(MoveContext moveContext, boolean defensible) {
        MoveContext context = moveContext;
        Player player = context.getPlayer();
        ArrayList<Card> trashed = new ArrayList<Card>();
        boolean[] gainCopper = new boolean[context.game.getPlayersInTurnOrder().length];

        int i = 0;
        for (Player targetPlayer : context.game.getPlayersInTurnOrder()) {
            // Hinterlands card details in the rules states that noble brigand is not defensible when triggered from a buy
            if (targetPlayer != player && (!defensible || !Util.isDefendedFromAttack(context.game, targetPlayer, this))) {
                targetPlayer.attacked(this, moveContext);
                MoveContext targetContext = new MoveContext(context.game, targetPlayer);
                targetContext.attackedPlayer = targetPlayer;
                boolean treasureRevealed = false;
                ArrayList<Card> silverOrGold = new ArrayList<Card>();

                List<Card> cardsToDiscard = new ArrayList<Card>();
                for (int j = 0; j < 2; j++) {
                    Card card = context.game.draw(targetContext, Cards.nobleBrigand, 2 - j);
                    if(card == null) {
                        break;
                    }
                    targetPlayer.reveal(card, this, targetContext);

                    if (card.is(Type.Treasure, targetPlayer, context)) {
                        treasureRevealed = true;
                    }

                    if(card.equals(Cards.silver) || card.equals(Cards.gold)) {
                        silverOrGold.add(card);
                    } else {
                        cardsToDiscard.add(card);
                    }
                }

                for (Card c: cardsToDiscard) {
                    targetPlayer.discard(c, this, targetContext);
                }

                if(!treasureRevealed) {
                    gainCopper[i] = true;
                }

                Card cardToTrash = null;

                if (silverOrGold.size() == 1) {
                    cardToTrash = silverOrGold.get(0);
                } else if (silverOrGold.size() == 2) {
                    if (silverOrGold.get(0).equals(silverOrGold.get(1))) {
                        cardToTrash = silverOrGold.get(0);
                        targetPlayer.discard(silverOrGold.get(1), this, targetContext);
                    } else {
                        cardToTrash = (player).controlPlayer.nobleBrigand_silverOrGoldToTrash(moveContext, silverOrGold.toArray(new Card[] {}));
                        cardToTrash = silverOrGold.get(silverOrGold.get(1).equals(cardToTrash) ? 1 : 0);
                        for (Card c : silverOrGold) {
                            if (!c.equals(cardToTrash)) {
                                targetPlayer.discard(c, this, targetContext);
                            }
                        }
                    }
                }

                if (cardToTrash != null) {
                    targetPlayer.trash(cardToTrash, this, targetContext);
                    trashed.add(cardToTrash);
                }
            }
            i++;
        }

        i = 0;
        for(Player targetPlayer : context.game.getPlayersInTurnOrder()) {
            if(gainCopper[i]) {
                MoveContext targetContext = new MoveContext(context.game, targetPlayer);
                targetPlayer.gainNewCard(Cards.copper, this, targetContext);
            }
            i++;
        }

        if (trashed.size() > 0) {
            for (Card c : trashed) {
                player.controlPlayer.gainCardAlreadyInPlay(Util.takeCard(context.game.trashPile, c), this, moveContext);
            }
        }
    }
    
    private void oasis(MoveContext context, Player currentPlayer) {
        if(currentPlayer.hand.size() > 0) {
            Card cardToDiscard = currentPlayer.controlPlayer.oasis_cardToDiscard(context);
            if(cardToDiscard == null || !currentPlayer.hand.contains(cardToDiscard)) {
                Util.playerError(currentPlayer, "Returned an invalid card to discard with Oasis, picking one for you.");
                cardToDiscard = currentPlayer.hand.get(0);
            }

            cardToDiscard = currentPlayer.hand.take(cardToDiscard);
            currentPlayer.reveal(cardToDiscard, this, context);
            currentPlayer.discard(cardToDiscard, this, context);
        }
    }
    
    private void oracle(Game game, MoveContext context, Player currentPlayer, PlayContext playContext) {
        for (Player targetPlayer : game.getPlayersInTurnOrder()) {
            if (targetPlayer == currentPlayer || !Util.isDefendedFromAttack(game, targetPlayer, this)) {
                targetPlayer.attacked(this, context);
                MoveContext targetContext = new MoveContext(game, targetPlayer);
                targetContext.attackedPlayer = targetPlayer;
                ArrayList<Card> cards = new ArrayList<Card>();
                for(int i=0; i < 2; i++) {
                    Card c = game.draw(targetContext, Cards.oracle, 2 - i);
                    if(c == null) {
                        break;
                    }
                    targetPlayer.reveal(c, this, targetContext);
                    cards.add(c);
                }

                if(cards.size() > 0) {
                    if(currentPlayer.controlPlayer.oracle_shouldDiscard(context, targetPlayer, cards)) {
                        for(Card c : cards) {
                            targetPlayer.discard(c, this, targetContext);
                        }
                    }
                    else {
                        Card[] order = (targetPlayer).controlPlayer.oracle_orderCards(context, cards.toArray(new Card[cards.size()]));
                        boolean bad = false;
                        if (order == null || order.length != cards.size()) {
                            bad = true;
                        } else {
                            ArrayList<Card> orderArray = new ArrayList<Card>();
                            for (Card card : order) {
                                orderArray.add(card);
                                if (!cards.contains(card)) {
                                    bad = true;
                                }
                            }

                            for (Card card : cards) {
                                if (!orderArray.contains(card)) {
                                    bad = true;
                                }
                            }
                        }

                        if (bad) {
                            Util.playerError(targetPlayer, "Oracle order cards error, ignoring.");
                            order = cards.toArray(new Card[cards.size()]);
                        }

                        for (int i = order.length - 1; i >= 0; i--) {
                            targetPlayer.putOnTopOfDeck(order[i]);
                        }
                    }
                }
            }
        }

        for(int i=0; i < 2; i++) {
            game.drawToHand(context, this, 2 - i, playContext);
        }
    }
    
    private void spiceMerchant(Game game, MoveContext context, Player currentPlayer, PlayContext playContext) {
        boolean handContainsTreasure = false;
        for(Card c : currentPlayer.hand) {
            if(c.is(Type.Treasure, currentPlayer, context)) {
                handContainsTreasure = true;
                break;
            }
        }

        if(handContainsTreasure) {
            Card treasure = currentPlayer.controlPlayer.spiceMerchant_treasureToTrash(context);
            if(treasure != null) {
                if(!currentPlayer.hand.contains(treasure) || !treasure.is(Type.Treasure, currentPlayer, context)) {
                    Util.playerError(currentPlayer, "Spice Merchant returned invalid card to trash from hand, ignoring.");
                }
                else {
                    currentPlayer.trashFromHand(treasure, this, context);

                    SpiceMerchantOption option = currentPlayer.controlPlayer.spiceMerchant_chooseOption(context);
                    if(option == SpiceMerchantOption.AddCardsAndAction) {
                        game.drawToHand(context, this, 2, playContext);
                        game.drawToHand(context, this, 1, playContext);
                        context.addActions(1, this);
                    }
                    else {
                        context.addCoins(2, this, playContext);
                        context.buys += 1;
                    }
                }
            }
        }
    }
    
    private void stables(Game game, MoveContext context, Player currentPlayer, PlayContext playContext) {
        boolean valid = false;
        for(Card c : currentPlayer.hand) {
            if(c.is(Type.Treasure, currentPlayer, context)) {
                valid = true;
            }
        }

        if(valid) {
            Card toDiscard = currentPlayer.controlPlayer.stables_treasureToDiscard(context);

            // this is optional, so ignore it if it's null or invalid
            if (toDiscard != null && currentPlayer.hand.contains(toDiscard) && toDiscard.is(Type.Treasure, currentPlayer, context)) {
                toDiscard = currentPlayer.hand.take(toDiscard);
                currentPlayer.reveal(toDiscard, this, context);
                currentPlayer.discard(toDiscard, this, context);
                context.addActions(1, this);

                for (int i = 0; i < 3; i++) {
                    game.drawToHand(context, this, 3 - i, playContext);
                }
            }
        }
    }

    private void trader(MoveContext context, Player currentPlayer) {
        if(currentPlayer.hand.size() > 0) {
            Card card = currentPlayer.controlPlayer.trader_cardToTrash(context);
            if(card == null || !currentPlayer.hand.contains(card)) {
                Util.playerError(currentPlayer, "Trader card to trash invalid, picking one");
                card = currentPlayer.hand.get(0);
            }

            int cost = card.getCost(context);
            currentPlayer.trashFromHand(card, this, context);
            for(int i=0; i < cost; i++) {
                if(currentPlayer.gainNewCard(Cards.silver, this, context) == null) {
                    break;
                }
            }
        }
    }

    // Second edition

    /** The other players who don't defend themselves. They may react before the attack does anything. */
    private ArrayList<Player> attackedPlayers(Game game, MoveContext context, Player currentPlayer) {
        ArrayList<Player> attacked = new ArrayList<Player>();
        for (Player player : game.getPlayersInTurnOrder()) {
            if (player != currentPlayer && !Util.isDefendedFromAttack(game, player, this)) {
                player.attacked(this, context);
                attacked.add(player);
            }
        }
        context.attackedPlayer = null; // the next choices are the current player's
        return attacked;
    }

    private void berserker(Game game, MoveContext context, Player currentPlayer) {
        ArrayList<Player> attacked = attackedPlayers(game, context, currentPlayer);

        int maxCost = getCost(context) - 1;
        Card toGain = null;
        if (canGainCardCosting(context, maxCost, 0, false, false))
            toGain = currentPlayer.controlPlayer.berserker_cardToObtain(context, maxCost);
        if (toGain != null) {
            if (isInSupply(context, toGain) && costsAtMost(context, toGain, maxCost, 0, false))
                currentPlayer.gainNewCard(toGain, this, context);
            else
                Util.playerError(currentPlayer, "Berserker card to gain invalid, ignoring.");
        }

        for (Player player : attacked) {
            if (player.hand.size() > 3) {
                MoveContext playerContext = new MoveContext(game, player);
                playerContext.attackedPlayer = player;
                Card[] cardsToKeep = player.controlPlayer.berserker_attack_cardsToKeep(playerContext);
                player.discardRemainingCardsFromHand(playerContext, cardsToKeep, this, 3);
            }
        }
    }

    /** When you gain Souk, trash up to 2 cards from your hand. */
    void soukGained(MoveContext context) {
        Player player = context.getPlayer();
        if (player.hand.isEmpty())
            return;
        Card[] cards = player.controlPlayer.souk_cardsToTrash(context);
        if (cards == null || cards.length == 0)
            return;
        if (cards.length > 2 || !Util.areCardsInHand(cards, context)) {
            Util.playerError(player, "Souk cards to trash invalid, ignoring.");
            return;
        }
        for (Card card : cards)
            player.trashFromHand(card, this, context);
    }

    private void weaver(MoveContext context, Player currentPlayer) {
        boolean canGainCard = canGainCardCosting(context, 4, 0, false, false);
        if (!canGainCard || currentPlayer.controlPlayer.weaver_chooseOption(context) == Player.WeaverOption.GainSilvers) {
            currentPlayer.gainNewCard(Cards.silver, this, context);
            currentPlayer.gainNewCard(Cards.silver, this, context);
            return;
        }
        Card toGain = currentPlayer.controlPlayer.weaver_cardToObtain(context);
        if (toGain != null && isInSupply(context, toGain) && costsAtMost(context, toGain, 4, 0, false))
            currentPlayer.gainNewCard(toGain, this, context);
        else
            Util.playerError(currentPlayer, "Weaver card to gain invalid, ignoring.");
    }

    private void wheelwright(MoveContext context, Player currentPlayer) {
        if (currentPlayer.hand.isEmpty())
            return;
        Card toDiscard = currentPlayer.controlPlayer.wheelwright_cardToDiscard(context);
        if (toDiscard == null)
            return;
        if (!currentPlayer.hand.contains(toDiscard)) {
            Util.playerError(currentPlayer, "Wheelwright card to discard invalid, ignoring.");
            return;
        }
        toDiscard = currentPlayer.hand.take(toDiscard);
        int cost = toDiscard.getCost(context);
        int debt = toDiscard.getDebtCost(context);
        boolean potion = toDiscard.costPotion();
        currentPlayer.discard(toDiscard, this, context);

        if (!canGainCardCosting(context, cost, debt, potion, true))
            return;
        Card toGain = currentPlayer.controlPlayer.wheelwright_cardToObtain(context, cost, debt, potion);
        if (toGain != null && isInSupply(context, toGain) && toGain.is(Type.Action) && costsAtMost(context, toGain, cost, debt, potion))
            currentPlayer.gainNewCard(toGain, this, context);
        else
            Util.playerError(currentPlayer, "Wheelwright card to gain invalid, ignoring.");
    }

    private void witchsHut(Game game, MoveContext context, Player currentPlayer) {
        ArrayList<Player> attacked = attackedPlayers(game, context, currentPlayer);

        CardList hand = currentPlayer.hand;
        Card[] toDiscard = hand.toArray();
        if (toDiscard.length > 2) {
            toDiscard = currentPlayer.controlPlayer.discardMultiple_cardsToDiscard(context, this, 2);
            if (toDiscard == null || toDiscard.length != 2 || !Util.areCardsInHand(toDiscard, context)) {
                Util.playerError(currentPlayer, "Witch's Hut discard error, just discarding the first 2.");
                toDiscard = new Card[] {hand.get(0), hand.get(1)};
            }
        }
        int actions = 0;
        for (int i = 0; i < toDiscard.length; i++) {
            toDiscard[i] = hand.take(toDiscard[i]);
            currentPlayer.reveal(toDiscard[i], this, context);
            if (toDiscard[i].is(Type.Action, currentPlayer))
                actions++;
        }
        for (Card card : toDiscard)
            currentPlayer.discard(card, this, context);

        if (actions == 2) {
            for (Player player : attacked)
                player.gainNewCard(Cards.curse, this, new MoveContext(game, player));
        }
    }

    private static boolean isInSupply(MoveContext context, Card card) {
        return Cards.isSupplyCard(card) && context.isCardOnTop(card);
    }

    private static boolean costsAtMost(MoveContext context, Card card, int cost, int debt, boolean potion) {
        return card.getCost(context) <= cost && card.getDebtCost(context) <= debt && (potion || !card.costPotion());
    }

    private static boolean canGainCardCosting(MoveContext context, int maxCost, int maxDebt, boolean potion, boolean onlyActions) {
        for (Card card : context.getCardsInGame(GetCardsInGameOptions.TopOfPiles, true)) {
            if (isInSupply(context, card) && costsAtMost(context, card, maxCost, maxDebt, potion) && (!onlyActions || card.is(Type.Action)))
                return true;
        }
        return false;
    }

    // The changes that the game's designer suggested

    void nobleBrigandChangedAttack(MoveContext context, List<Player> attacked) {
        Player currentPlayer = context.getPlayer();
        ArrayList<Card> trashed = new ArrayList<Card>();
        ArrayList<Player> withoutTreasure = new ArrayList<Player>();
        for (Player player : attacked) {
            MoveContext playerContext = new MoveContext(context.game, player);
            playerContext.attackedPlayer = player;
            ArrayList<Card> revealed = new ArrayList<Card>();
            ArrayList<Card> canTrash = new ArrayList<Card>();
            boolean hasTreasure = false;
            for (int i = 0; i < 2; i++) {
                Card card = context.game.draw(playerContext, this, 2 - i);
                if (card == null)
                    break;
                player.reveal(card, this, playerContext);
                revealed.add(card);
                if (card.is(Type.Treasure, player, playerContext)) {
                    hasTreasure = true;
                    if (!card.equals(Cards.copper))
                        canTrash.add(card);
                }
            }
            if (!hasTreasure)
                withoutTreasure.add(player);

            if (!canTrash.isEmpty()) {
                Card toTrash = canTrash.get(0);
                if (canTrash.size() == 2 && !toTrash.equals(canTrash.get(1))) {
                    toTrash = player.controlPlayer.nobleBrigandChanged_treasureToTrash(playerContext, canTrash.toArray(new Card[0]));
                    if (toTrash == null || !canTrash.contains(toTrash)) {
                        Util.playerError(player, "Noble Brigand card to trash invalid, picking the first one.");
                        toTrash = canTrash.get(0);
                    }
                }
                toTrash = Util.takeCard(revealed, toTrash);
                player.trash(toTrash, this, playerContext);
                trashed.add(toTrash);
            }
            for (Card card : revealed)
                player.discard(card, this, playerContext);
        }
        for (Player player : withoutTreasure)
            player.gainNewCard(Cards.copper, this, new MoveContext(context.game, player));

        for (Card card : trashed) {
            if (context.game.trashPile.contains(card) && currentPlayer.controlPlayer.nobleBrigandChanged_shouldGain(context, card))
                currentPlayer.controlPlayer.gainCardAlreadyInPlay(Util.takeCard(context.game.trashPile, card), this, context);
        }
    }

    private void oracleChanged(Game game, MoveContext context, Player currentPlayer, PlayContext playContext) {
        if (currentPlayer.hand.isEmpty())
            return;
        Card toTrash = currentPlayer.controlPlayer.oracleChanged_cardToTrash(context);
        if (toTrash == null || !currentPlayer.hand.contains(toTrash)) {
            Util.playerError(currentPlayer, "Oracle card to trash invalid, picking the first one.");
            toTrash = currentPlayer.hand.get(0);
        }
        int cards = toTrash.getCost(context);
        currentPlayer.trashFromHand(toTrash, this, context);
        for (int i = 0; i < cards; i++)
            game.drawToHand(context, this, cards - i, playContext);
    }
}
