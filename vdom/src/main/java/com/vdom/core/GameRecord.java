package com.vdom.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.vdom.comms.Event;
import com.vdom.comms.Event.EType;
import com.vdom.comms.Event.EventObject;
import com.vdom.comms.GameStatus;

/**
 * An unfinished game in a file. It doesn't contain the cards on the table, but how the game started and all choices
 * of the human player. With the same seed and the same choices, the engine arrives at exactly the same table again.
 * To be sure, every choice is saved with a checksum of the table at that moment.
 */
public class GameRecord {
    /** Starts the saved game instead of a new one, when it is the only argument of a new game. */
    public static final String CONTINUE = "-continue";

    private static final String VERSION = "androminion game 5";
    /** Saved before version 13.2b, see Game.savedBefore132 */
    private static final String VERSION_BEFORE_132 = "androminion game 4";
    /** Version 11.6b: presets with Platinum and Colony or Shelters only by chance, and Seaside's second edition without Cutpurse */
    private static final String VERSION_BEFORE_117 = "androminion game 3";
    /** Before version 11.6b: games without the second editions of Seaside and Prosperity, and with the old computer players */
    private static final String VERSION_BEFORE_116 = "androminion game 2";
    /** The first version: games in which Mint trashes the Treasures when it is bought, not when it is gained */
    private static final String VERSION_MINT_ON_BUY = "androminion game 1";

    private static File file;
    private static GameRecord current;

    private final long seed;
    private final String[] args;
    /** What happened in the game, see add(). */
    private final List<String[]> steps = new ArrayList<String[]>();
    private int position = 0;
    private int turn = 1;
    private long playTime = 0;
    private String[] options;
    private boolean closed = false;
    private boolean continued = false;
    private boolean mintOnBuy = false;
    private boolean before116 = false;
    private boolean before117 = false;
    private boolean before132 = false;
    /** How many choices the record has, see canUndo() */
    private int choices = 0;

    private GameRecord(long seed, String[] args) {
        this.seed = seed;
        this.args = args;
    }

    /** @param file where games are saved, or null if they shouldn't be */
    public static synchronized void setFile(File file) {
        GameRecord.file = file;
    }

    /** @return the game that is being played, or null if it isn't saved */
    public static synchronized GameRecord getCurrent() {
        return current;
    }

    /** Replaces the saved game with a new one. */
    static synchronized GameRecord start(long seed, String[] args) {
        current = null;
        if (file == null)
            return null;
        GameRecord record = new GameRecord(seed, args);
        StringBuilder text = new StringBuilder(VERSION + "\nseed\t" + seed + "\n");
        for (String arg : args)
            text.append("arg\t").append(arg).append('\n');
        try {
            write(text.append("start\n").toString(), false);
            current = record;
        } catch (IOException e) {
            e.printStackTrace();
            file.delete();
        }
        return current;
    }

    /** Continues the saved game. */
    static synchronized GameRecord resume() {
        current = load(file);
        if (current != null)
            current.continued = true;
        return current;
    }

    /** Don't save what happens from now on, e.g. because the game is played over the network. */
    static synchronized void stop() {
        current = null;
    }

    /** @return the saved game, or null if there is none */
    public static synchronized GameRecord load(File file) {
        if (file == null || !file.exists())
            return null;
        try {
            byte[] bytes = read(file);
            // The last line is incomplete if the app was closed while it was written
            int length = bytes.length;
            while (length > 0 && bytes[length - 1] != '\n')
                length--;
            if (length < bytes.length) {
                RandomAccessFile access = new RandomAccessFile(file, "rw");
                access.setLength(length);
                access.close();
            }
            return parse(new String(bytes, 0, length, "UTF-8").split("\n"));
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private static GameRecord parse(String[] lines) {
        if (!Arrays.asList(VERSION, VERSION_BEFORE_132, VERSION_BEFORE_117, VERSION_BEFORE_116, VERSION_MINT_ON_BUY).contains(lines[0]))
            return null;
        long seed = Long.parseLong(lines[1].split("\t")[1]);
        ArrayList<String> args = new ArrayList<String>();
        int i = 2;
        for (; !lines[i].equals("start"); i++)
            args.add(lines[i].substring(lines[i].indexOf('\t') + 1));

        GameRecord record = new GameRecord(seed, args.toArray(new String[0]));
        record.mintOnBuy = lines[0].equals(VERSION_MINT_ON_BUY);
        record.before132 = !lines[0].equals(VERSION);
        record.before117 = record.before132 && !lines[0].equals(VERSION_BEFORE_132);
        record.before116 = record.before117 && !lines[0].equals(VERSION_BEFORE_117);
        for (i++; i < lines.length; i++) {
            String[] step = lines[i].split("\t", -1);
            if (step[0].equals("time")) {
                record.playTime = Long.parseLong(step[1]);
            } else if (step[0].equals("turn")) {
                record.turn = Integer.parseInt(step[1]);
            } else {
                record.steps.add(step);
                if (step[0].equals("choice"))
                    record.choices++;
            }
        }
        return record;
    }

    public long getSeed() {
        return seed;
    }

    public String[] getArgs() {
        String[] args = this.args.clone();
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("Chuck (AI)")) // his name before version 11.7b
                args[i] = "Bakula (AI)";
        }
        return args;
    }

    /** @return whether the game was started with the old rule of Mint. It goes on with it, as its choices only fit to that. */
    boolean isMintOnBuy() {
        return mintOnBuy;
    }

    /** @return whether the game was started before version 11.6b, see Game.savedBefore116 */
    boolean isBefore116() {
        return before116;
    }

    /** @return whether the game was started before version 13.2b, see Game.savedBefore132 */
    public boolean isBefore132() {
        return before132;
    }

    /** @return whether the game was started before version 11.7b, see Game.savedBefore117 */
    boolean isBefore117() {
        return before117;
    }

    public synchronized int getTurn() {
        return turn;
    }

    /** The player has to choose something in this turn. With several people, the turn of the one who is furthest. */
    synchronized void setTurn(int turn) {
        if (turn > this.turn) {
            this.turn = turn;
            append("turn\t" + turn);
        }
    }

    /** @return how long the game has been played, in milliseconds */
    public synchronized long getPlayTime() {
        return playTime;
    }

    public synchronized void setPlayTime(long playTime) {
        this.playTime = playTime;
        append("time\t" + playTime);
    }

    /** @return whether this game was interrupted before. It may not have any choices yet. */
    boolean isContinued() {
        return continued;
    }

    /** @return whether there are choices left that were made before the game was interrupted */
    synchronized boolean hasChoices() {
        for (int i = position; i < steps.size(); i++) {
            if (steps.get(i)[0].equals("choice"))
                return true;
        }
        return false;
    }

    /** @return the kind of the next choice, or null if there is none */
    synchronized EType getNextType() {
        for (int i = position; i < steps.size(); i++) {
            if (steps.get(i)[0].equals("choice") && steps.get(i).length > 2) {
                try {
                    return EType.valueOf(steps.get(i)[2]);
                } catch (IllegalArgumentException e) { // the file is damaged
                    return null;
                }
            }
        }
        return null;
    }

    /**
     * @param checksum see getChecksum()
     * @return what the player chose before the game was interrupted, or null if the saved game doesn't fit
     */
    synchronized Event nextChoice(int checksum) {
        try {
            return readChoice(checksum);
        } catch (RuntimeException e) { // the file is damaged
            e.printStackTrace();
            return null;
        }
    }

    private Event readChoice(int checksum) {
        while (position < steps.size()) {
            String[] step = steps.get(position++);
            if (step[0].equals("options")) {
                applyOptions(step);
                continue;
            }
            if (Integer.parseInt(step[1]) != checksum)
                return null;
            Event choice = new Event(EType.valueOf(step[2])).setInteger(Integer.parseInt(step[3])).setBoolean(step[4].equals("1"));
            if (!step[5].equals("-")) {
                String[] numbers = step[5].isEmpty() ? new String[0] : step[5].split(",");
                int[] is = new int[numbers.length];
                for (int i = 0; i < is.length; i++)
                    is[i] = Integer.parseInt(numbers[i]);
                choice.setObject(new EventObject(is));
            }
            return choice;
        }
        return null;
    }

    /** Options that were changed after the last choice. */
    synchronized void applyLastOptions() {
        while (position < steps.size()) {
            String[] step = steps.get(position++);
            if (step[0].equals("options"))
                applyOptions(step);
        }
    }

    private void applyOptions(String[] step) {
        options = Arrays.copyOfRange(step, 1, step.length);
        Game.processUserPrefArgs(options);
    }

    synchronized void addChoice(int checksum, Event choice) {
        choices++;
        StringBuilder numbers = new StringBuilder();
        if (choice.o == null || choice.o.is == null) {
            numbers.append('-');
        } else {
            for (int i : choice.o.is)
                numbers.append(numbers.length() > 0 ? "," : "").append(i);
        }
        append("choice\t" + checksum + "\t" + choice.t.name() + "\t" + choice.i + "\t" + (choice.b ? 1 : 0) + "\t" + numbers);
    }

    /** The player has changed the options during the game. They have an effect from the next choice on. */
    public synchronized void setOptions(String[] args) {
        if (Arrays.equals(args, options))
            return;
        options = args.clone();
        Game.processUserPrefArgs(options);
        StringBuilder line = new StringBuilder("options");
        for (String arg : args)
            line.append('\t').append(arg);
        append(line.toString());
    }

    /** @return whether the game that is being played has a choice that can be taken back */
    public static synchronized boolean canUndo() {
        return current != null && current.choices > 0;
    }

    /**
     * Takes back the last choice: it is removed from the saved game, with the turn marks after it. Continuing the
     * game then replays it without that choice, and the player gets the same question again. Setting changes
     * after it stay.
     * @return false if there is no choice to take back
     */
    public static synchronized boolean undoLastChoice() {
        if (file == null || !file.exists())
            return false;
        try {
            String content = new String(read(file), "UTF-8");
            // Without a last line that was only half written, as in load()
            String[] lines = content.substring(0, content.lastIndexOf('\n') + 1).split("\n");
            int last = -1;
            for (int i = 0; i < lines.length; i++) {
                if (lines[i].startsWith("choice\t"))
                    last = i;
            }
            if (last < 0)
                return false;
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < lines.length; i++) {
                if (i != last && !lines[i].isEmpty() && !(i > last && lines[i].startsWith("turn\t")))
                    text.append(lines[i]).append('\n');
            }
            // The game that is still running must not write into the shortened record
            if (current != null)
                current.closed = true;
            current = null;
            write(text.toString(), false);
            return true;
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** The game is over, or can't be continued. */
    synchronized void delete() {
        closed = true;
        synchronized (GameRecord.class) {
            if (current == this) {
                current = null;
                file.delete();
            }
        }
    }

    private void append(String line) {
        synchronized (GameRecord.class) {
            if (closed || current != this)
                return; // another game has been started in the meantime
            try {
                write(line + "\n", true);
            } catch (IOException e) {
                e.printStackTrace();
                delete(); // a game with a gap can't be restored
            }
        }
    }

    private static void write(String text, boolean append) throws IOException {
        FileOutputStream out = new FileOutputStream(file, append);
        try {
            out.write(text.getBytes("UTF-8"));
        } finally {
            out.close();
        }
    }

    private static byte[] read(File file) throws IOException {
        InputStream in = new FileInputStream(file);
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n = in.read(buffer); n >= 0; n = in.read(buffer))
                bytes.write(buffer, 0, n);
            return bytes.toByteArray();
        } finally {
            in.close();
        }
    }

    /** @return a number that depends on everything that is on the table and on what the player has to choose */
    static int getChecksum(GameStatus gs, Event question) {
        int checksum = question.t.name().hashCode();
        for (int[] numbers : new int[][] { gs.turnCounts, gs.turnStatus, gs.supplySizes, gs.deckSizes, gs.handSizes, gs.numCards,
                gs.myHand, gs.playedCards, gs.trashPile, gs.myTavern, gs.myExile, gs.costs, gs.victoryTokens, gs.debtTokens,
                gs.guildsCoinTokens, gs.villagers, { question.i, question.b ? 1 : 0 } })
            checksum = checksum * 31 + Arrays.hashCode(numbers);
        if (question.o != null && question.o.sco != null)
            checksum = checksum * 31 + question.o.sco.allowedCards.hashCode() + question.o.sco.pickType.name().hashCode();
        if (question.o != null && question.o.os != null)
            checksum = checksum * 31 + question.o.os.length;
        if (question.o != null && question.o.is != null)
            checksum = checksum * 31 + Arrays.hashCode(question.o.is);
        return checksum;
    }
}
