package com.mehtank.androminion.util;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import android.content.Context;
import android.util.AtomicFile;

import com.vdom.api.GameType;
import com.vdom.core.CardSet;

/**
 * The games that were finished on this device, for the statistics: a private file with one game in each line, the newest
 * at the end. A line that can't be read is left out, so that the others stay.
 */
public class GameHistory {
    static final int MAX_GAMES = 200;

    public static class Player {
        public final String name;
        public final int points, turns;
        public final boolean isWinner;
        /** Whether this is a person on this device */
        public final boolean isPerson;

        public Player(String name, int points, int turns, boolean isWinner, boolean isPerson) {
            this.name = name;
            this.points = points;
            this.turns = turns;
            this.isWinner = isWinner;
            this.isPerson = isPerson;
        }
    }

    public static class Game {
        /** When it ended, and how long it was played, both in milliseconds */
        public final long ended, playTime;
        /** In the order of their turns, which is also that of their colours */
        public final List<Player> players = new ArrayList<Player>();
        /** Every player's points after each of their turns, as in GameStatus. Empty if it isn't known. */
        public int[][] points = new int[0][];
        /** The names that the engine has for the kingdom cards, and for the Events and the like after them */
        public final List<String> cards = new ArrayList<String>();
        /**
         * The cards with which the game started as its start command had them, e.g. also Platinum and which card was the
         * Bane, see GameActivity.getLastCards(). Empty for games before 11.6b.
         */
        public final List<String> setup = new ArrayList<String>();

        /** The name of the GameType, or null for other games and those before 11.7b */
        public String preset;

        public Game(long ended, long playTime) {
            this.ended = ended;
            this.playTime = playTime;
        }

        /** @return the preset that was played, also if it was with "Rematch", or null */
        public GameType getPreset() {
            for (GameType type : GameType.values()) {
                if (type.name().equals(preset))
                    return type;
            }
            return CardSet.findPreset(cards);
        }
    }

    private static AtomicFile getFile(Context context) {
        return new AtomicFile(new File(context.getFilesDir(), "game_history.txt"));
    }

    public static synchronized void add(Context context, Game game) {
        try {
            List<String> lines = readLines(context);
            lines.add(write(game));
            AtomicFile file = getFile(context);
            FileOutputStream out = file.startWrite();
            try {
                StringBuilder text = new StringBuilder();
                for (String line : lines.subList(Math.max(0, lines.size() - MAX_GAMES), lines.size()))
                    text.append(line).append('\n');
                out.write(text.toString().getBytes(StandardCharsets.UTF_8));
                file.finishWrite(out);
            } catch (IOException e) {
                file.failWrite(out); // the games before this one stay
                throw e;
            }
        } catch (IOException | JSONException e) {
            e.printStackTrace();
        }
    }

    /** @return the games, the newest first */
    public static synchronized List<Game> load(Context context) {
        List<Game> games = new ArrayList<Game>();
        for (String line : readLines(context)) {
            try {
                games.add(read(line));
            } catch (JSONException e) {
                e.printStackTrace(); // damaged
            }
        }
        Collections.reverse(games);
        return games;
    }

    public static synchronized void clear(Context context) {
        getFile(context).delete();
    }

    private static List<String> readLines(Context context) {
        List<String> lines = new ArrayList<String>();
        // openRead() also finds the backup of a write that was interrupted
        try (BufferedReader in = new BufferedReader(new InputStreamReader(getFile(context).openRead(), StandardCharsets.UTF_8))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                if (!line.isEmpty())
                    lines.add(line);
            }
        } catch (FileNotFoundException e) {
            // no game yet
        } catch (IOException e) {
            e.printStackTrace();
        }
        return lines;
    }

    // ------------------------------------------------------------------ one line

    private static String write(Game game) throws JSONException {
        JSONArray players = new JSONArray();
        for (Player player : game.players)
            players.put(new JSONObject().put("name", player.name).put("points", player.points).put("turns", player.turns)
                    .put("winner", player.isWinner).put("person", player.isPerson));
        JSONArray points = new JSONArray();
        for (int[] ofPlayer : game.points) {
            JSONArray turns = new JSONArray();
            for (int p : ofPlayer)
                turns.put(p);
            points.put(turns);
        }
        return new JSONObject().put("ended", game.ended).put("time", game.playTime).put("players", players)
                .put("points", points).put("cards", new JSONArray(game.cards)).put("setup", new JSONArray(game.setup))
                .putOpt("preset", game.preset).toString();
    }

    private static Game read(String line) throws JSONException {
        JSONObject json = new JSONObject(line);
        Game game = new Game(json.getLong("ended"), json.getLong("time"));
        JSONArray players = json.getJSONArray("players");
        for (int i = 0; i < players.length(); i++) {
            JSONObject player = players.getJSONObject(i);
            game.players.add(new Player(player.getString("name"), player.getInt("points"), player.getInt("turns"),
                    player.getBoolean("winner"), player.getBoolean("person")));
        }
        if (game.players.isEmpty())
            throw new JSONException("Nobody played");
        JSONArray points = json.getJSONArray("points");
        game.points = new int[points.length()][];
        for (int i = 0; i < game.points.length; i++) {
            JSONArray turns = points.getJSONArray(i);
            game.points[i] = new int[turns.length()];
            for (int turn = 0; turn < game.points[i].length; turn++)
                game.points[i][turn] = turns.getInt(turn);
        }
        JSONArray cards = json.getJSONArray("cards");
        for (int i = 0; i < cards.length(); i++)
            game.cards.add(cards.getString(i));
        JSONArray setup = json.optJSONArray("setup");
        for (int i = 0; setup != null && i < setup.length(); i++)
            game.setup.add(setup.getString(i));
        game.preset = json.has("preset") ? json.getString("preset") : null;
        return game;
    }
}
