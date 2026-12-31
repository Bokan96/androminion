package com.vdom.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;

import com.vdom.comms.Comms;
import com.vdom.comms.Event;
import com.vdom.comms.Event.EType;
import com.vdom.comms.Event.EventObject;
import com.vdom.comms.EventHandler;

// TODO(matt): On second thought, it looks like this might be fine staying in the app's code.
// It looks like you don't need this to have a RemotePlayer talk to the Game; the point of this is
// to hook together the app to the Game code.

public class VDomServer implements EventHandler {
    private static final String TAG = "VDomServer";

    private final boolean DEBUGGING = true;

    private CountDownLatch waitingPlayers = new CountDownLatch(0);

    /**
     * This class will be run when a new game was created,
     * it is given all the arguments from the game preceded with a -
     * as well as all the player names
     *
     */

    private class GameStarter implements Runnable {
        private static final String TAG = "GameStarter";

        private String[] args;
        private long seed;
        public GameStarter(String[] args, long seed) {
            this.args = args;
            this.seed = seed;
        }
        @Override
        public void run() {
            isRunning = true;
            waitForLastGame();
            try {
                Game.setSeed(seed);
                Game.go(args, false); // don't call main(), which is only for commandline calling and catches the ExitException which /we want to handle here/.
            } catch (ExitException e) {
                debug("Game exception!");
                e.printStackTrace();
                //clean = "ExitException in Game.java\n" + e.toString();
            } catch (RuntimeException e) {
                if (isCurrentGame())
                    throw e;
                // The player has left this game, so an error in its last moments doesn't matter
                e.printStackTrace();
            }
            debug("Game ended!");
            if (isCurrentGame()) {
                isRunning = false;
                endGame();
            }
        }

        /** Games share a lot of static fields. If the last one is still running, it would disturb this one. */
        private void waitForLastGame() {
            synchronized (VDomServer.class) {
                Thread last = lastGame;
                lastGame = Thread.currentThread();
                if (last == null)
                    return;
                try {
                    last.join(10000);
                } catch (InterruptedException e) {
                    // start anyway
                }
            }
        }

        /** @return false if the player has left this game and maybe started another one */
        private boolean isCurrentGame() {
            return gt == Thread.currentThread();
        }
    }

    static final String remotePlayerString = "Human Player";

    /**
     * @return whether a seat is for a person on this device. The first one is "Human Player", the others of a game
     * with several people "Human Player:" and their name. Only the app uses the name, the engine gets it in HELLO.
     */
    static boolean isHuman(String player) {
        return player.equals(remotePlayerString) || player.startsWith(remotePlayerString + ":");
    }
    /**
     * List of all players name => classname
     */
    static final HashMap<String, String> allPlayers = new HashMap<String, String> ();
    static {
        allPlayers.put(remotePlayerString, "com.vdom.core.RemotePlayer");
        // allPlayers.put("Drew's VDom player (AI)", "com.vdom.drew.VDomPlayer@http://www.delvegames.com/DrewsVDomPlayer.jar");
        // allPlayers.put("Best yet (AI)", "net.spack.vdom.BestYet@http://earlcahill.com/myVdom.jar");
    };

    private static final int PORT = 1251;

    public static VDomServer me;  // will be the only instance of this class
    public static int maxPause = 300000; // 5 minutes in ms
    static boolean debugOutput = false;

    String gameType;
    ArrayList<String> gamePlayers = new ArrayList<String>();
    ArrayList<RemotePlayer> remotePlayers = new ArrayList<RemotePlayer>();

    private static Thread lastGame;

    volatile Thread gt;
    boolean isStarted = false;
    boolean isRunning = false;
    Comms comm;
    Thread commThread;

    @Override
    public void debug(String str) {
        if (DEBUGGING)
            System.out.println(str);
    }
    public void error(String str) {
        // System.err.println(str);
    }

    public int getPort() {
        if (comm == null)
            return 0;
        return comm.getPort();
    }
    public String getHost() {
        if (comm == null)
            return null;
        return comm.getHost();
    }

    /**
     * initialize one instance of VDomServer.
     *
     * This one instance is stored in 'me'. Also
     * run me.start().
     *
     * @param args list of players 'name' 'classname'
     */
    public static void main(String[] args) {
        if (args != null)
            for (int i=0; i<args.length-1; i += 2)
                allPlayers.put(args[i], args[i+1]);

        if (args[args.length-1].endsWith("debug"))
            debugOutput = true;

        me = new VDomServer();
        me.start();
    }

    private void start() {
        RemotePlayer.setVdomserver(this);
        connect();
    }
    private void connect() {
        try {
            comm = new Comms(this, PORT);
        } catch (IOException e) {
            e.printStackTrace(); // another copy of the app can use it, e.g. in a work profile
            try {
                comm = new Comms(this, 0);
            } catch (IOException e2) {
                throw new IllegalStateException("Could not start the server", e2);
            }
        }
    }
    private void disconnect() {
        if (comm == null) {
            start();
            return;
        }

        comm.stop();
        comm = null;
        commThread = null;
    }
    private void reconnect() {
        disconnect();
        connect();
    }

    /**
     * @return the port of this person's seat if it waits for them, otherwise 0: for someone on another phone whose
     *         seat has opened again after a lost connection. Asked in the app's own process, not through this server's
     *         connection, which serves one client at a time.
     */
    public int getOpenSeat(String name) {
        if (!isStarted || name == null)
            return 0;
        synchronized (remotePlayers) {
            for (RemotePlayer rp : remotePlayers) {
                if (name.equals(rp.getPlayerName()) && !rp.hasJoined() && rp.getPort() > 0)
                    return rp.getPort();
            }
        }
        return 0;
    }

    /**
     * returns game stats as an event
     * is sent as a reply to HELLO
     * @return
     */
    private Event gameStats() {
        Event e = new Event(EType.GAMESTATS)
                .setBoolean(isStarted);

        if (isStarted) {
            //    while (!isRunning); // WE SOLVE THIS WITH THE COUNTDOWN LATCH
            while (true) {
                try {
                    waitingPlayers.await();
                    break;
                } catch (InterruptedException ie) {}
            }
            int currentHuman = 0;
            ArrayList<String> runningStrings = new ArrayList<String>();
            // The seats of people are made one after the other: the next one only when the last one has been taken
            ArrayList<RemotePlayer> registered;
            synchronized (remotePlayers) {
                registered = new ArrayList<RemotePlayer>(remotePlayers);
            }

            for (String s : gamePlayers) {  // We infer gamePlayers from the Game.java-command line arguments we received via the STARTGAME event.
                if (isHuman(s) && currentHuman >= registered.size()) {
                    runningStrings.add("Human player (not connected)");
                } else if (isHuman(s)) {   // the player is human
                    RemotePlayer rp = registered.get(currentHuman++);
                    String name = "Human player";
                    if (rp.getPlayerName() != "")
                        name += ": " + rp.getPlayerName(); // name is now "Human player: <chosen player name>"
                    if (rp.hasJoined())
                        runningStrings.add(name + " (playing)");
                    else if (rp.getPort() > 0)
                        runningStrings.add(name + " (seat open)||" + rp.getPort());
                    else
                        runningStrings.add(name + " (not connected)");

                } else
                    runningStrings.add(s);
            }
            // runningStrings: list of strings "Human player: <player name> (playing|seat open|not connected)"
            // (not connected) happens only in race conditions, since the RemotePlayer thread sets its port shortly after setting
            e.setString(gameType)
                    .setObject(new EventObject(runningStrings.toArray(new String[0])));
        } else {
            // TODO(matt): to be fixed.  The code that was here was dead, and we might need to
            // modify something here to get a "join game" kind of dialog.  But we'll see about that
            // later.
        }
        return e;
    }

    /**
     * Gets executed in response to the STARTGAME event
     * runs Game.main(args) as a new thread
     * @param args the event's eventobject string list
     * args[0]: gameType
     */
    private void startGame(String[] args) {
        /*
           Cards cs = new Cards();
           int cardNum = 0;
           for (Field f : cs.getClass().getFields()) {
           try {
           Object o = f.get(null);
           if (o instanceof Card) {
           Card c = (Card) o;
           System.out.println(c.getName());
           comm.send(RemotePlayer.cardPacket(c, cardNum++));
           }
           } catch (Exception e) {}
           }
           */
        endGame(); // the player may have left the last game only a moment ago
        gamePlayers.clear();
        remotePlayers.clear();

        long seed = new Random().nextLong();
        boolean continued = args[0].equals(GameRecord.CONTINUE);
        Game.errataMintOnBuy = false;
        Game.savedBefore116 = false;
        Game.savedBefore117 = false;
        Game.savedBefore132 = false;
        if (continued) {
            GameRecord record = GameRecord.resume();
            args = record.getArgs();
            seed = record.getSeed();
            Game.errataMintOnBuy = record.isMintOnBuy();
            Game.savedBefore116 = record.isBefore116();
            Game.savedBefore117 = record.isBefore117();
            Game.savedBefore132 = record.isBefore132();
        }

        ArrayList<String> gameArgs = new ArrayList<String>();

        gameType = args[0];
        gameArgs.add("-type" + args[0]);
        if (debugOutput)
            gameArgs.add("-debug");

        for (int i=1; i < args.length; i++) {
            if(!args[i].startsWith("-")) {
                if(args[i].equalsIgnoreCase(Player.RANDOM_AI)) {
                    args[i] = this.getRandomAI(args);
                }

                gamePlayers.add(args[i]);

                gameArgs.add(allPlayers.get(isHuman(args[i]) ? remotePlayerString : args[i]));
            } else {
                gameArgs.add(args[i]);
            }
        }
        if (!continued) {
            // After the random players have got their names. All people play on this device, so their games are saved.
            if (countHumans(gamePlayers) > 0)
                GameRecord.start(seed, args);
            else
                GameRecord.stop();
        }
        waitingPlayers = new CountDownLatch(1); // TODO: how many humans are there?
        isStarted = true;
        gt = new Thread(new GameStarter(gameArgs.toArray(new String[0]), seed));
        gt.start();
        //    try {
        //        Thread.sleep(1000); // Made obsolete by CountDownLatch
        //    } catch (InterruptedException e) {}
    }

    private static int countHumans(List<String> players) {
        int humans = 0;
        for (String player : players)
            if (isHuman(player))
                humans++;
        return humans;
    }

    public void registerRemotePlayer(RemotePlayer rp) {
        if (!isStarted) { // the player left while the game was still being set up
            rp.kill_game();
            return;
        }
        synchronized (remotePlayers) {
            remotePlayers.add(rp);
        }
        waitingPlayers.countDown();
    }
    @Override
    public boolean handle(Event e) {
        boolean reconnect = true;
        switch (e.t) {
            case STARTGAME:
                startGame(e.o.ss);  // execute Game.main()
                //$FALL-THROUGH$
                // !!!!!!!! NO BREAK !!!!!!!!!!!
            case HELLO:
                /*
                 * The following try/catch block is made obsolete by the addition of sendErrorHandler.
                 */
                //            try {
                comm.put_ts(gameStats());
                reconnect = false;
                //            } catch (IOException e1) {
                //                debug("Error sending game stats, restarting server.");
                //            }
                break;

            case DISCONNECT:
                reconnect = true;
                break;

            default:
                reconnect = false;
        }
        if (!reconnect)
            return true;

        reconnect();
        return true;
    }

    @Override
    public void sendErrorHandler(Exception e) {
        debug("Error while sending something; restarting server.");
        reconnect(); // Yes, this is thread-safe, so it may be executed from here, even though
        // sendErrorHandler is executed in a different thread from the rest.
    }

    public void endGame() {
        if (isStarted) {
            ArrayList<RemotePlayer> players;
            synchronized (remotePlayers) {
                players = new ArrayList<RemotePlayer>(remotePlayers);
            }
            for (RemotePlayer rp : players) {
                try {
                    rp.sendQuit();
                } catch (Exception e) {
                    // whatever
                }
            }

            if (isRunning) {
                // What we actually /want/ to do here: kill the vdom-thread. It ends where it waits for one of the
                // people, so all of them have to stop waiting; otherwise the next game waits for this one, too.
                for (RemotePlayer rp : players)
                    rp.kill_game();
            }
            gamePlayers.clear();
            remotePlayers.clear();
            gt = null;

            isStarted = false;
        }
    }

    public void quit() {
        endGame();
        disconnect();
    }

    public String getRandomAI(final String[] args) {
        final List<String> playersInGame = new ArrayList<String>();
        final List<String> randomPlayers = new ArrayList<String>();

        for(String arg : args) {
            if(arg.contains(" (AI)")) {
                playersInGame.add(arg);
            }
        }

        for(String player : allPlayers.keySet()) {
            if(player.contains(" (AI)") && !playersInGame.contains(player)) {
                randomPlayers.add(player);
            }
        }

        final Random rand = new Random(System.currentTimeMillis());

        return randomPlayers.get(rand.nextInt(randomPlayers.size()));
    }

}
