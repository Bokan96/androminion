package com.vdom.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.vdom.api.Card;
import com.vdom.api.GameEvent;
import com.vdom.api.GameEvent.EventType;

/**
 * Finds out what a person has achieved in a game, from the events of the engine. There is one for each person and game.
 * The names of the achievements are those in the app, see its class Achievements.
 */
class AchievementChecks {
    private final RemotePlayer me;
    /** What the app has been told already, see achieved() */
    private final Set<String> told = new HashSet<String>();

    // In this turn, whoever's it is
    private int foolsGolds, horses, ways, boons;
    // Since a card was played last
    private int goldsFromMap;
    private boolean moatShown;
    // In this game
    private int attacksBlocked;
    private boolean owed10;

    AchievementChecks(RemotePlayer me) {
        this.me = me;
    }

    void check(GameEvent event) {
        checkGeneral(event.getContext(), event.getType());
        checkExpansions(event);
    }

    /** The first ones. They come with a full status, which saved games depend on, see RemotePlayer.achievement(). */
    private void checkGeneral(MoveContext context, EventType eventType) {
        if (eventType == EventType.GameOver) {
            int provinces = 0;
            int curses = 0;
            for(Card c : me.getAllCards()) {
                if(c.equals(Cards.province)) {
                    provinces++;
                }
                if(c.equals(Cards.curse)) {
                    curses++;
                }
            }
            if(provinces == 8 && Game.players.length == 2) {
                me.achievement(context, "2players8provinces");
            }
            if(provinces >= 10 && (Game.players.length == 3 || Game.players.length == 4)) {
                me.achievement(context, "3or4players10provinces");
            }
            int vp = me.getVPs();
            boolean won = Game.numPlayers > 1;
            for(Player opp : context.game.getPlayersInTurnOrder()) {
                if(opp != me && (opp.getVPs() > vp || opp.getVPs() == vp && opp.getTurnCount() < me.getTurnCount())) {
                    won = false;
                }
            }
            if(won && vp >= 100) {
                me.achievement(context, "score100");
                
                // without Prosperity?
                boolean prosperity = false;
                if (context.game.isColonyInGame() || context.game.isPlatInGame()) {
                    prosperity = true;
                }
                else {
                    Card[] cards = context.getCardsInGame(GetCardsInGameOptions.Placeholders, false);
                    for (Card card : cards) {
                        if (Cards.isSupplyCard(card) && card.getExpansion() == Expansion.Prosperity) {
                            prosperity = true;
                            break;
                        }
                    }
                }
                if (!prosperity) {
                    me.achievement(context, "score100withoutProsperity");
                }
            }
            if(won && vp >= 500) {
                me.achievement(context, "score500");
            }
            boolean beatBy50 = true;
            boolean skunk = false;
            boolean beatBy1 = false;
            boolean equalVp = false;
            for(Player opp : context.game.getPlayersInTurnOrder()) {
                if(opp != me) {
                    int oppVP = opp.getVPs();
                    if(oppVP <= 0) {
                        skunk = true;
                    }
                    if(vp == oppVP) {
                        equalVp = true;
                    }
                    if(vp == oppVP + 1) {
                        beatBy1 = true;
                    }
                    if(vp <= oppVP + 50) {
                        beatBy50 = false;
                    }
                }
            }
            if(won && beatBy50) {
                me.achievement(context, "score50more");
            }
            if(won && skunk) {
                me.achievement(context, "skunk");
            }
            if(won && beatBy1 && !equalVp) {
                me.achievement(context, "score1more");
            }

            if(won && !me.achievementSingleCardFailed) {
                me.achievement(context, "singlecard");
            }
            if(won && curses == 13) {
                me.achievement(context, "13curses");
            }
            // no cards left in the Supply
            boolean allEmpty = true;
            Card[] cards = context.getCardsInGame(GetCardsInGameOptions.Placeholders, true);
            for (Card card : cards) {
                if (Cards.isSupplyCard(card) && !context.game.isPileEmpty(card)) {
                    allEmpty = false;
                    break;
                }
            }
            if(won && allEmpty) {
                me.achievement(context, "allEmpty");
            }

        } else if (eventType == EventType.TurnEnd) {
            if(context != null && context.getPlayer() == me && context.vpsGainedThisTurn > 30) {
                me.achievement(context, "gainmorethan30inaturn");
            }
            if(context != null && context.getPlayer() == me) {
                int tacticians = 0;
                for (int i = 0; i < context.player.startTurnDurationEffects.size(); i++)
                {
                    if (context.player.startTurnDurationEffects.get(i).effect.equals(Cards.tactician))
                        tacticians++;
                }
                if (tacticians >= 2)
                    me.achievement(context, "2tacticians");
            }
        } else if (eventType == EventType.OverpayForCard) {
            if (context != null && context.getPlayer() == me && context.overpayAmount >= 10) {
                me.achievement(context, "overpayby10ormore");
            }
        } else if (eventType == EventType.GuildsTokenObtained) {
            if (context != null && me.getGuildsCoinTokenCount() >= 50) {
                me.achievement(context, "stockpile50tokens");
            }
        } else if (eventType == EventType.CardTrashed) {
            if(context != null && context.getPlayer() == me && context.cardsTrashedThisTurn > 5) {
                me.achievement(context, "trash5inaturn");
            }
        }
    }

    /** Three for each expansion */
    private void checkExpansions(GameEvent event) {
        EventType type = event.getType();
        if (type == EventType.TurnBegin) {
            foolsGolds = horses = ways = boons = 0;
        } else if (type == EventType.PlayingCard) {
            goldsFromMap = 0;
            moatShown = false;
        }
        if (event.getPlayer() != me || event.getContext() == null)
            return;

        Card card = event.getCard();
        switch (type) {
        case PlayingCard:
            checkPlayed(card);
            checkCardsInPlay();
            break;
        case PlayedCard: // what it played itself, e.g. with Golem, is in play now, too
        case TurnBegin: // Durations stay in play
            checkCardsInPlay();
            break;
        case UsedWay:
            achieveIf(++ways >= 4, "menagerie_ways");
            break;
        case PlayerDefended:
            // An attack counts once, however often the Moat is shown
            if (Cards.moat.equals(card) && !moatShown) {
                moatShown = true;
                achieveIf(++attacksBlocked >= 3, "base_moat");
            }
            break;
        case CardObtained:
            if (event.otherPlayer == null)
                checkGained(card, event.responsible);
            break;
        case ReceivedBoonHex:
            if (card != null && card.is(Type.Boon))
                achieveIf(++boons >= 3, "nocturne_boons");
            break;
        case VillagersTokensObtained:
            achieveIf(me.getVillagers() >= 10, "renaissance_villagers");
            break;
        case DebtTokensObtained:
            owed10 |= me.getDebtTokenCount() >= 10;
            break;
        case TurnEnd:
            checkOwned();
            break;
        case GameOver:
            checkOwned();
            checkEnd();
            break;
        default:
            break;
        }
    }

    private void checkPlayed(Card card) {
        if (Cards.foolsGold.equals(card))
            achieveIf(++foolsGolds >= 4, "hinterlands_foolsgold");
        else if (Cards.horse.equals(card))
            achieveIf(++horses >= 5, "menagerie_horses");
        else if (Cards.bank.equals(card))
            achieveIf(me.getCoinsNow(card, me, true) >= 8, "prosperity_bank");
        else if (Cards.philosophersStone.equals(card))
            achieveIf(me.getCoinsNow(card, me, true) >= 8, "alchemy_stone");
    }

    private void checkCardsInPlay() {
        achieveIf(countInPlay(Cards.throneRoom) >= 3, "base_thronerooms");
        achieveIf(countInPlay(Cards.conspirator) >= 3, "intrigue_conspirators");
        achieveIf(countInPlay(Cards.alchemist) >= 4, "alchemy_alchemists");
        achieveIf(countInPlay(Cards.highway) >= 3, "hinterlands_highways");
        achieveIf(countInPlay(Cards.merchantGuild) >= 3, "guilds_merchantguilds");
        achieveIf(countInPlay(Cards.champion) >= 1, "adventures_champion");
        achieveIf(me.getCardCount(Type.Duration, me.playedCards.toArrayList()) >= 5, "seaside_durations");
    }

    private int countInPlay(Card card) {
        return Util.getCardCount(me.playedCards, card);
    }

    private void checkGained(Card card, Card responsible) {
        if (Cards.gold.equals(card) && Cards.treasureMap.equals(responsible))
            achieveIf(++goldsFromMap >= 4, "seaside_treasuremap");
        else if (Cards.province.equals(card) && Cards.hornOfPlenty.equals(responsible))
            achieved("cornucopia_hornofplenty");
        else if (Cards.province.equals(card) && Cards.butcher.equals(responsible))
            achieved("guilds_butcher");
    }

    /** After each turn: what the player has, wherever it is */
    private void checkOwned() {
        ArrayList<Card> cards = me.getAllCards();
        achieveIf(me.getIsland().size() >= 6, "seaside_island");
        achieveIf(me.getTavern().size() >= 5, "adventures_tavern");
        achieveIf(me.getExile().size() >= 8, "menagerie_exile");
        achieveIf(me.getVictoryTokens() >= 30, "prosperity_vptokens");
        achieveIf(me.getCardCount(Type.Prize, cards) >= 3, "cornucopia_prizes");
        achieveIf(cards.contains(Cards.teacher), "adventures_teacher");
        achieveIf(cards.contains(Cards.ghost) && cards.contains(Cards.imp) && cards.contains(Cards.willOWisp), "nocturne_spirits");
        int artifacts = 0;
        for (Card state : me.states)
            artifacts += state.is(Type.Artifact) ? 1 : 0;
        achieveIf(artifacts >= 3, "renaissance_artifacts");
    }

    private void checkEnd() {
        ArrayList<Card> cards = me.getAllCards();
        achieveIf(Util.getCardCount(cards, Cards.rats) >= 10, "darkages_rats");
        Map<Card, Integer> points = me.getVictoryPointTotals();
        achieveIf(getLandmarkPoints(points) + getLandmarkPoints(me.getVictoryTokensTotals()) >= 20, "empires_landmarks");

        if (!hasWon())
            return;
        achieveIf(getPointsEach(Cards.gardens, cards, points) >= 4, "base_gardens");
        achieveIf(getPointsEach(Cards.duke, cards, points) >= 5, "intrigue_duke");
        achieveIf(getPointsEach(Cards.vineyard, cards, points) >= 5, "alchemy_vineyard");
        achieveIf(getPointsEach(Cards.fairgrounds, cards, points) >= 6, "cornucopia_fairgrounds");
        achieveIf(getPointsEach(Cards.silkRoad, cards, points) >= 4, "hinterlands_silkroad");
        achieveIf(getPointsEach(Cards.feodum, cards, points) >= 4, "darkages_feodum");
        int both = 0;
        for (Card card : cards)
            both += card.is(Type.Victory, me) && (card.is(Type.Action, me) || card.is(Type.Treasure, me)) ? 1 : 0;
        achieveIf(both >= 5, "intrigue_twotypes");
        achieveIf(Util.getCardCount(cards, Cards.colony) >= 5, "prosperity_colonies");
        achieveIf(me.getCardCount(Type.Ruins, cards) >= 5, "darkages_ruins");
        achieveIf(me.getGuildsCoinTokenCount() >= 15, "guilds_coffers");
        achieveIf(me.getCastleCardCount(me) >= 5, "empires_castles");
        achieveIf(owed10, "empires_debt");
        achieveIf(me.states.contains(Cards.twiceMiserable), "nocturne_miserable");
        achieveIf(me.getProjectsBought().size() >= 2, "renaissance_projects");
    }

    /** @param points of each card, or the tokens that each card gave */
    private static int getLandmarkPoints(Map<Card, Integer> points) {
        int sum = 0;
        for (Map.Entry<Card, Integer> entry : points.entrySet())
            sum += entry.getKey().is(Type.Landmark) ? entry.getValue() : 0;
        return sum;
    }

    private static int getPointsEach(Card card, ArrayList<Card> cards, Map<Card, Integer> points) {
        int count = Util.getCardCount(cards, card);
        return count == 0 || !points.containsKey(card) ? 0 : points.get(card) / count;
    }

    private boolean hasWon() {
        for (Player other : me.game.getPlayersInTurnOrder()) {
            if (other != me && (other.getVPs() > me.getVPs() || other.getVPs() == me.getVPs() && other.getTurnCount() < me.getTurnCount()))
                return false;
        }
        return Game.numPlayers > 1;
    }

    private void achieveIf(boolean done, String name) {
        if (done)
            achieved(name);
    }

    /** Tells the app, once in a game. It remembers what the player achieved before. */
    private void achieved(String name) {
        if (told.add(name))
            me.tellAchieved(name);
    }
}
