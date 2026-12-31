package com.mehtank.androminion.activities;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.Log;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.widget.Toolbar;
import androidx.lifecycle.Lifecycle;
import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;
import com.mehtank.androminion.server.GameNotifications;
import com.mehtank.androminion.server.DominionServer;
import com.mehtank.androminion.ui.AchievementNotice;
import com.mehtank.androminion.ui.BottomInputView;
import com.mehtank.androminion.ui.GameTable;
import com.mehtank.androminion.ui.GameTableViews;
import com.mehtank.androminion.ui.Strings;
import com.mehtank.androminion.fragments.StartGameFragment;
import com.mehtank.androminion.util.Achievements;
import com.mehtank.androminion.util.GameOptions;
import com.mehtank.androminion.util.Music;
import com.mehtank.androminion.util.SoundEffects;
import com.mehtank.androminion.util.TableBackground;
import com.mehtank.androminion.util.ThemeSetter;
import com.vdom.api.Card;
import com.vdom.comms.Comms;
import com.vdom.comms.Event;
import com.vdom.comms.Event.EType;
import com.vdom.comms.Event.EventObject;
import com.vdom.comms.EventHandler;
import com.vdom.comms.GameStatus;
import com.vdom.comms.MyCard;
import com.vdom.comms.NewGame;
import com.vdom.core.Game;
import com.mehtank.androminion.netplay.Frame;
import com.mehtank.androminion.netplay.GuestSession;
import com.mehtank.androminion.netplay.HostSession;
import com.mehtank.androminion.netplay.NetPlay;
import com.mehtank.androminion.util.FullScreen;
import com.vdom.core.GameRecord;
import com.vdom.core.VDomServer;

import androidx.core.graphics.Insets;
import androidx.core.view.DisplayCutoutCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * How all this works:
 * 
 * if this activity is onCreated without saved instance state and without
 * "command"-"extra", it spawns the startgameactivity, which in turn runs the
 * startgamefragment. the startgamefragment asks the user about parameters of
 * the new game and returns to the startgameactivity, which runs *this* activity
 * again, this time *with* "command".
 * 
 * On creation, we had also created a server intent (DominionServer), which
 * instantiated VDomServer, which started a vdom.comms server and listened on a
 * hardcoded port. when we are run with "command", we send ourselves the
 * STARTGAME event directly, which causes us to connect to the server with the
 * given port, and send it the STARTGAME event. This causes the server to create
 * a thread which contains Game.main() with the arguments we had in this
 * activity's "command" List of Strings. The server sends back a GAMESTATS
 * event.
 * 
 * When the server ran the Game.main(), it gave it a string referencing
 * RemotePlayer.java. RemotePlayer.java is executed by the vdom engine, and it
 * gets all the information that a player would usually get. RemotePlayer also
 * listens on a custom port for someone to connect. This port is reported to us
 * here with the GAMESTATS event, see takeSeats().
 * 
 * This makes us /disconnect/ from the vdomserver and /connect/ to the
 * RemotePlayer.
 * 
 * We send it a HELLO message, which the RemotePlayer responds to by giving the
 * list of other players and cards. We create a GameTable object, which gives us
 * the game view.
 * 
 * Everything that happens in the game from then on is sent to us as an event,
 * which we handle and respond to. The response contains the information about
 * what we are doing.
 *
 * Several people can play on this device. Each of them has a seat: a RemotePlayer with its own connection. The engine
 * only makes the next seat when the last one has been taken, so we ask the server for it again. The log comes from the
 * first seat, the cards on the table from the person who has the device, see Seat.
 */

public class GameActivity extends AppActivity implements EventHandler {
	private static final String TAG = "GameActivity";

	private GameActivity top = this;

	private FrameLayout topView;
	private GameTable gt;
	private View splash;

	/** With this extra set to true, the unfinished game is continued. */
	public static final String EXTRA_CONTINUE = "continue";

	private boolean gameRunning = false;
	private boolean restoring = false; // The unfinished game is being restored
	private boolean stopped = false;
	private long nextEvent = 0; // When the app can show the next event of the engine. Only used by its thread.
	private String appearance; // Settings that need a new screen when they are changed
	private long lastBackClick = 0;

	/** The connection to the server, while the seats are taken */
	private volatile Comms serverComm;
	/** The people who play on this device. The first one is the owner, who gets the log and the achievements. */
	private final ArrayList<Seat> seats = new ArrayList<Seat>();
	/** The person who has the device: their cards are shown, and they answer */
	private int activeSeat = 0;
	/** Who has the device when the next game starts: after Undo, the person who has pressed it */
	private int firstSeat = 0;
	/** In a network game on the host: the people on other phones, see NetPlay. Their seats go to HostSession. */
	private final Set<String> remoteNames = new HashSet<String>();
	/** This phone is a guest of a network game: no engine here, its one seat connects through GuestSession */
	private boolean guestMode;
	/** The people on other phones whose connection is lost (host), see showNetworkNotice() */
	private final Set<String> lostGuests = new java.util.LinkedHashSet<String>();
	/** This guest's connection to the host is lost */
	private boolean linkLost;
	/** The final score is on the table: when the host leaves now, the guest keeps looking at it */
	private boolean finalShown;
	/** How long the host waits for the seat of someone on another phone to be taken */
	private static final long REMOTE_SEAT_MS = 3 * 60 * 1000;
	/** A question for another person, shown when they have taken the device */
	private Event pendingQuestion;
	private int pendingSeat;
	private View passCover;
	/** When the cover was shown. A tap right after that was meant for the last person's turn, not to take the device. */
	private long passCoverShown;
	/** Counts the games, so that events of a game that has been left are ignored */
	private volatile int startGeneration = 0;

	private boolean gotQuit = false;
	private static long lastLostConnection = 0;

	private final boolean DEBUGGING = false;

	/** A person on this device, with their own seat in the engine */
	private class Seat implements EventHandler {
		final int index;
		final String name;
		final int generation;
		volatile Comms comm;
		/** Counted down when the engine has given this person their seat */
		final CountDownLatch joined = new CountDownLatch(1);
		/** The last full status of this person, to show their cards when they get the device. Only on the main thread. */
		Event lastStatus;

		Seat(int index, String name, int generation) {
			this.index = index;
			this.name = name;
			this.generation = generation;
		}

		@Override
		public boolean handle(Event e) {
			if (e.t == EType.NEWGAME) {
				joined.countDown();
				if (index > 0)
					return true; // the table is set up once, by the first seat
			}
			schedule(e, index, generation);
			return true;
		}

		@Override
		public void debug(String s) {
			GameActivity.this.debug(s);
		}

		@Override
		public void sendErrorHandler(Exception e) {
			// need to asynchronously tell the UI-thread to call lostConnection().
			mHandler.sendMessage(Message.obtain(mHandler, MESSAGE_LOSTCONNECTION, 0, generation));
		}
	}

	/** The server only answers, the thread that takes the seats waits for it */
	private final EventHandler serverHandler = new EventHandler() {
		@Override
		public boolean handle(Event e) {
			return false;
		}

		@Override
		public void debug(String s) {
			GameActivity.this.debug(s);
		}

		@Override
		public void sendErrorHandler(Exception e) {
		}
	};

	private final ActivityResultLauncher<Intent> activityResultLauncher = registerForActivityResult(
			new ActivityResultContracts.StartActivityForResult(),
			result -> {
				if (result.getResultCode() == Activity.RESULT_OK) {
					Intent data = result.getData();
					if (data!= null && data.hasExtra("command")) {
						ArrayList<String> strs = data.getStringArrayListExtra("command");
						if (NetPlay.countNetworkSeats(strs) > 0) {
							// People on other phones join in the lobby first, which then opens a new game screen
							startActivity(NetPlay.startIntent(this, strs));
							finish();
							return;
						}
						startGameWhenServerReady(strs);
					}
				}
			});

	@Override
	public void onCreate(Bundle savedInstanceState) {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(top);
		ThemeSetter.setTheme(this);
		ThemeSetter.setLanguage(this);
		super.onCreate(savedInstanceState);
		Strings.initContext(this); // the table needs its texts from the beginning, also without the engine's service

		topView = (FrameLayout) getLayoutInflater().inflate(R.layout.activity_game, null);
		setContentView(topView);
		FullScreen.hideStatusBar(getWindow());
		ViewCompat.setOnApplyWindowInsetsListener(getWindow().getDecorView(), this::applyInsets);

		/*
		 * Disable Strict mode (quick fix to make it run with targetSDKversion
		 * 16). Should be properly fixed by putting all network dependent
		 * behavior in a seperate thread.
		 */
		// if (Build.VERSION.SDK_INT >= 11) {
		// StrictMode.ThreadPolicy policy = new
		// StrictMode.ThreadPolicy.Builder().permitAll().build();
		// StrictMode.setThreadPolicy(policy);
		// }

		SoundEffects.open(this);

		gt = (GameTable) findViewById(R.id.gameTable);
		splash = findViewById(R.id.splash);
		passCover = findViewById(R.id.passDevice);
		SoundEffects.setOnClickListener(passCover, v -> takeDevice());
		setUpActionBar();

		getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
			@Override
			public void handleOnBackPressed() {
				if (!gt.closeLog())
					leaveGame();
			}
		});

		appearance = ThemeSetter.getAppearance(this);

		guestMode = getIntent().getBooleanExtra(NetPlay.EXTRA_GUEST, false);
		ArrayList<String> guests = getIntent().getStringArrayListExtra(NetPlay.EXTRA_GUESTS);
		if (guests != null)
			remoteNames.addAll(guests);
		if (guestMode || !remoteNames.isEmpty()) {
			// The others wait for this phone, so it doesn't go to sleep
			getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
			gt.setReplayAllowed(false);
		}
		if (guestMode) {
			if (savedInstanceState == null)
				TableBackground.startGame(this);
			startGuest();
			return;
		}

		if (!remoteNames.isEmpty() && NetPlay.host() == null) {
			// Android has closed the app while it was hosting: the others have gone. Continue opens the lobby again.
			finish();
			return;
		}

		GameRecord.setFile(getSavedGame(this));
		startServer();

		if (savedInstanceState != null || getIntent().getBooleanExtra(EXTRA_CONTINUE, false)) {
			// Android has closed the app in the background, or the player wants to go on with an earlier game
			if (GameRecord.load(getSavedGame(this)) != null)
				continueGame();
			else
				finish();
		} else {
			if (getIntent().hasExtra("command")) {
				startGameWhenServerReady(getIntent().getStringArrayListExtra("command"));
			} else if (getIntent().hasExtra("cards")) {
				Intent i = new Intent(this, StartGameActivity.class);
				i.putExtras(getIntent());
				activityResultLauncher.launch(i);
			}
		}
	}

	/**
	 * @param withOthers whether other people play on this device, too. Then "You" would be confusing.
	 * @return the name of the owner of this device in a game
	 */
	public static String getOwnerName(Context context, boolean withOthers) {
		String name = PreferenceManager.getDefaultSharedPreferences(context).getString("name", "").trim();
		if (!withOthers)
			return name.isEmpty() || isDefaultName(context, name) ? context.getString(R.string.you) : name;
		return name.isEmpty() || isDefaultName(context, name) ? context.getString(R.string.player) + " 1" : name;
	}

	/** @return whether the name in the settings hasn't been changed: it is "You" in one of the languages of the app */
	private static boolean isDefaultName(Context context, String name) {
		for (String lang : context.getResources().getStringArray(R.array.userlang_keys)) {
			Configuration config = new Configuration(context.getResources().getConfiguration());
			if ("sr".equals(lang))
				config.setLocale(Locale.forLanguageTag("sr-Latn"));
			else if (!"default".equals(lang))
				config.setLocale(new Locale(lang));
			if (name.equals(context.createConfigurationContext(config).getString(R.string.you)))
				return true;
		}
		return false;
	}

	/** @return the people of a game, the owner first, from its start command or from the saved game */
	private ArrayList<String> getPeople(String[] command) {
		String[] args = command;
		if (args.length > 0 && args[0].equals(GameRecord.CONTINUE)) {
			GameRecord record = GameRecord.load(getSavedGame(this));
			args = record != null ? record.getArgs() : new String[0];
		}
		ArrayList<String> others = new ArrayList<String>();
		for (String arg : args) {
			if (arg.startsWith(StartGameFragment.PERSON_PREFIX))
				others.add(arg.substring(StartGameFragment.PERSON_PREFIX.length()));
		}
		ArrayList<String> people = new ArrayList<String>();
		people.add(getOwnerName(this, !others.isEmpty()));
		people.addAll(others);
		return people;
	}

	/** @return the file with the unfinished game. It only exists if there is one. */
	public static File getSavedGame(Context context) {
		return new File(context.getFilesDir(), "unfinished_game.txt");
	}

	/** @return whether there is a choice to take back. Not in a network game: the others' choices would be undone, too. */
	public boolean canUndo() {
		return gameRunning && !restoring && !guestMode && remoteNames.isEmpty() && GameRecord.canUndo();
	}

	/** Takes back the last choice: the game is replayed without it, see GameRecord.undoLastChoice(). */
	public void undo() {
		if (GameRecord.undoLastChoice()) {
			firstSeat = activeSeat; // if the choice was somebody else's, the device goes back to them, see ask()
			continueGame();
		}
	}

	private void continueGame() {
		restoring = true;
		((TextView) findViewById(R.id.splashText)).setText(R.string.loading_game);
		ArrayList<String> command = new ArrayList<String>();
		command.add(GameRecord.CONTINUE);
		startGameWhenServerReady(command);
	}

	/** An achievement that the owner of the device has just unlocked */
	public void showAchievement(Achievements.Achievement achievement) {
		((AchievementNotice) findViewById(R.id.achievementNotice)).show(achievement);
	}

	/** The table as the settings say, see TableBackground. Also behind a pass of the device. */
	private void showTableBackground() {
		getWindow().setBackgroundDrawable(TableBackground.get(this));
		passCover.setBackground(TableBackground.get(this));
		splash.setBackground(TableBackground.get(this));
	}

	/** If it is necessary after a change of the settings, builds the screen again and continues the game there. */
	private boolean restartForAppearance() {
		if (!gameRunning || restoring || GameRecord.getCurrent() == null || ThemeSetter.getAppearance(this).equals(appearance))
			return false;
		applyOptions();
		recreate();
		return true;
	}

	/** Options like quick play can be changed during a game. */
	private void applyOptions() {
		String[] options = GameOptions.get(this).toArray(new String[0]);
		GameRecord record = GameRecord.getCurrent();
		if (record != null)
			record.setOptions(options);
		else
			Game.processUserPrefArgs(options);
	}

	/** Puts the top bar of the table into the app bar, so that they don't take up two rows. */
	private void setUpActionBar() {
		ActionBar bar = getSupportActionBar();
		if (bar == null)
			return;
		TypedArray colors = bar.getThemedContext().obtainStyledAttributes(new int[] { android.R.attr.textColorPrimary });
		View turnBar = gt.takeTurnBar(colors.getColor(0, Color.WHITE));
		colors.recycle();
		bar.setDisplayShowTitleEnabled(false);
		bar.setDisplayShowCustomEnabled(true);
		bar.setCustomView(turnBar, new ActionBar.LayoutParams(ActionBar.LayoutParams.MATCH_PARENT, ActionBar.LayoutParams.MATCH_PARENT));
		if (turnBar.getParent() instanceof Toolbar) {
			Toolbar toolbar = (Toolbar) turnBar.getParent();
			toolbar.setContentInsetsRelative(getResources().getDimensionPixelSize(R.dimen.margin_supply), toolbar.getContentInsetEnd());
		}
	}

	/** The part of the screen that the camera takes up at the top, or empty */
	private final Rect camera = new Rect();
	/** Whether the top bar is next to the camera, and so at the top of the screen. Otherwise it is below it. */
	private boolean besideCamera;

	/** @return whether the camera is within the top bar */
	public boolean isCameraInTopBar() {
		return besideCamera && !camera.isEmpty();
	}

	/** Moves the top bar next to the camera or below it, when that changes: with its size, or with Potions in the game */
	public void placeTopBar() {
		if (besideCamera != gt.leavesRoomFor(camera))
			ViewCompat.requestApplyInsets(getWindow().getDecorView());
	}

	/** The table also has the height of the clock, which is hidden, and of the camera, unless that would cover an icon */
	private WindowInsetsCompat applyInsets(View decor, WindowInsetsCompat insets) {
		DisplayCutoutCompat cutout = insets.getDisplayCutout();
		camera.setEmpty();
		int below = 0;
		if (cutout != null && cutout.getSafeInsetTop() > 0) {
			below = cutout.getSafeInsetTop();
			for (Rect part : cutout.getBoundingRects()) {
				if (part.top < below)
					camera.union(part);
			}
		}
		besideCamera = gt.leavesRoomFor(camera);
		int top = besideCamera ? 0 : below;
		Insets sides = insets.getInsets(WindowInsetsCompat.Type.displayCutout());
		return ViewCompat.onApplyWindowInsets(decor, new WindowInsetsCompat.Builder(insets)
				.setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, top, 0, 0))
				.setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(sides.left, top, sides.right, sides.bottom))
				.build());
	}

	/**
	 * Starts a new game with the cards and the players of the current or the last game, with a new shuffle. The engine
	 * ends a game that is still running.
	 */
	public void replay() {
		ArrayList<String> command = getReplayCommand();
		if (command == null) {
			startNewGame(); // nothing to repeat yet
			return;
		}
		startGameWhenServerReady(command);
	}

	/** @return the start command, like the start screen makes it for "Last played", or null if it isn't known */
	private ArrayList<String> getReplayCommand() {
		String[] names = gt.getRealNames();
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
		int cardCount = prefs.getInt("LastCardCount", 0);
		if (names == null || cardCount == 0)
			return null;

		ArrayList<String> command = new ArrayList<String>();
		command.add("Random");
		command.add(StartGameFragment.HUMANPLAYER);
		// The computer players are known by their names. A nickname can't be one of them, see SettingsFragment.
		List<String> computerPlayers = Arrays.asList(StartGameFragment.PLAYERTYPES);
		// In the same order, from the owner on. Who begins is drawn again.
		List<String> order = new ArrayList<String>(Arrays.asList(names));
		if (!seats.isEmpty() && order.contains(seats.get(0).name))
			Collections.rotate(order, -order.indexOf(seats.get(0).name));
		for (String playerName : order) {
			if (computerPlayers.contains(playerName + " (AI)"))
				command.add(playerName + " (AI)");
			for (int i = 1; i < seats.size(); i++) {
				if (seats.get(i).name.equals(playerName))
					command.add(StartGameFragment.PERSON_PREFIX + playerName);
			}
		}
		command.add(Game.SEAT_ORDER_ARG);
		command.addAll(GameOptions.get(this));

		command.add("-cards=" + TextUtils.join("-", getLastCards(this)));
		return command;
	}

	/** @return the cards of the current or the last game, as the start command has them, see saveLastCards() */
	public static List<String> getLastCards(Context context) {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
		List<String> cards = new ArrayList<String>();
		for (int i = 0; i < prefs.getInt("LastCardCount", 0); i++)
			cards.add(prefs.getString("LastCard" + i, ""));
		for (int i = 0; i < prefs.getInt("LastDruidBoonCount", 0); i++)
			cards.add(prefs.getString("LastDruidBoon" + i, ""));
		return cards;
	}

	/** The game is saved and can be continued from there. The menu is usually below the game, but not always. */
	public void goToMainMenu() {
		Intent menu = new Intent(this, MenuActivity.class);
		menu.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
		startActivity(menu);
		finish();
	}

	/** The player wants to go back. Only leaves the game when that happens twice. */
	private void leaveGame() {
		long now = System.currentTimeMillis();
		if (now - lastBackClick < 3000) // 3 seconds
			finish();
		else {
			lastBackClick = now;
			Toast.makeText(top, getString(R.string.toast_quitconfirm), Toast.LENGTH_SHORT).show();
		}
	}

	/** Whether the table is on the screen: if not, a network game says with a notification that it waits, see ask() */
	private boolean inFront;

	@Override
	protected void onStart() {
		super.onStart();
		inFront = true;
		GameNotifications.hideWaiting(this);
	}

	@Override
	protected void onStop() {
		inFront = false;
		super.onStop();
	}

	@Override
	protected void onPause() {
		super.onPause();
		if (gameRunning && !restoring && !guestMode) { // a guest has no game record, the host keeps it
			gt.pauseGameTimer();
			GameRecord record = GameRecord.getCurrent();
			if (record != null)
				record.setPlayTime(gt.getPlayTime());
		}
		if (isFinishing())
			stopGame(); // onDestroy can come a lot later, when the next game has already started
	}

	@Override
	public void onResume() {
		super.onResume();
		ThemeSetter.setTheme(this);
		ThemeSetter.setLanguage(this);
		getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);

		if (gt.isCardStyleOutdated())
			gt.applyCardStyle();
		showTableBackground();
		if (restartForAppearance())
			return;
		if (gameRunning && !restoring) {
			applyOptions();
			gt.resumeGameTimer();
		}
	}

	/** Dark mode or another text size, for example: Android then goes back to the phone's language */
	@Override
	public void onConfigurationChanged(Configuration newConfig) {
		super.onConfigurationChanged(newConfig);
		ThemeSetter.setLanguage(this);
	}

	private boolean serverReady = false;
	private Runnable whenServerReady = null;

	private final ServiceConnection serverConnection = new ServiceConnection() {
		@Override
		public void onServiceConnected(ComponentName name, IBinder service) {
			serverReady = true;
			if (whenServerReady != null) {
				whenServerReady.run();
				whenServerReady = null;
			}
		}

		@Override
		public void onServiceDisconnected(ComponentName name) {
		}
	};

	/**
	 * Binds to the server instead of starting it. Android stops started services about a minute after the
	 * app goes to the background, which ended the game. A bound service lives as long as this activity.
	 */
	void startServer() {
		serverBound = bindService(new Intent(this, DominionServer.class), serverConnection, BIND_AUTO_CREATE);
	}

	/** Only if bound: a guest has no engine, and a screen that closes at once never binds */
	void stopServer() {
		if (serverBound)
			unbindService(serverConnection);
		serverBound = false;
	}

	private boolean serverBound;

	/** Connecting before the server is listening fails, so wait for it if necessary. */
	private void startGameWhenServerReady(ArrayList<String> command) {
		boolean isNew = !command.contains(GameRecord.CONTINUE);
		if (isNew)
			TableBackground.startGame(this);
		Music.gameStarts(isNew);
		closeQuestionPanels();
		Runnable start = () -> handle(new Event(EType.STARTGAME).setObject(new EventObject(command.toArray(new String[0]))));
		if (serverReady) {
			start.run();
		} else {
			whenServerReady = start;
		}
	}

	@Override
	public boolean onCreateOptionsMenu(Menu menu) {
		MenuInflater inflater = getMenuInflater();
		inflater.inflate(R.menu.game_menu, menu);
		return super.onCreateOptionsMenu(menu);
	}

	@Override
	public boolean onPrepareOptionsMenu(Menu menu) {
		// Starting another game would replace the saved game
		// A network game can't start again, nor go back: the others' choices would be undone
		boolean network = guestMode || !remoteNames.isEmpty();
		menu.findItem(R.id.startgame_menu).setVisible(!gameRunning && !restoring && !network);
		menu.findItem(R.id.restart_menu).setVisible(gameRunning && !restoring && !network);
		menu.findItem(R.id.undo_menu).setVisible(canUndo());
		return super.onPrepareOptionsMenu(menu);
	}

	@Override
	public boolean onMenuOpened(int featureId, @NonNull Menu menu) {
		SoundEffects.menuOpened(this);
		return super.onMenuOpened(featureId, menu);
	}

	@Override
	public boolean onOptionsItemSelected(MenuItem item) {
		super.onOptionsItemSelected(item);
		int id = item.getItemId();
		SoundEffects.menuChosen(this, id == R.id.undo_menu ? SoundEffects.Sound.UNDO
				: id == R.id.quit_menu ? SoundEffects.Sound.DESELECT : SoundEffects.Sound.SELECT);
		if (id == R.id.startgame_menu) {
			startNewGame();
			return true;
		} else if (id == R.id.undo_menu) {
			undo();
			return true;
		} else if (id == R.id.restart_menu) {
			new AlertDialog.Builder(this)
					.setMessage(R.string.restart_confirm)
					.setPositiveButton(R.string.restart_menu, (dialog, which) -> replay())
					.setNegativeButton(android.R.string.cancel, null)
					.show();
			return true;
		} else if (id == R.id.rules_menu) {
			startActivity(new Intent(this, RulesActivity.class));
			return true;
		} else if (id == R.id.settings_menu) {
			startActivity(new Intent(this, SettingsActivity.class));
			return true;
		} else if (id == R.id.quit_menu) {
			goToMainMenu();
			return true;
		}
		return false;
	}

	@Override
	public boolean onKeyDown(int keyCode, KeyEvent event) {
		if (keyCode == KeyEvent.KEYCODE_SEARCH) {
			gt.logToggle();
		}
		return super.onKeyDown(keyCode, event);
	}

	@Override
	public void onDestroy() {
		stopGame();
		SoundEffects.close();
		super.onDestroy();
		// System.exit(0);
	}

	private void stopGame() {
		if (stopped)
			return;
		stopped = true;
		if (isFinishing())
			com.vdom.core.Cards.curseIsTreasure = false; // only in a game with Charlatan, not in the glossary
		startGeneration++; // a thread that still takes seats shouldn't report anything
		mHandler.removeCallbacksAndMessages(null);
		disconnect();
		stopServer();
		if (isFinishing()) { // not when the screen is only built again
			Music.gameLeft();
			GameNotifications.hideWaiting(this);
			if (!remoteNames.isEmpty()) {
				NetPlay.stopHosting(Frame.BYE_ENDED);
				NetPlay.hostingDone(this);
			}
			if (guestMode)
				NetPlay.leaveGuest();
		}
	}

	public void addView(View v) {
		topView.addView(v);
		if (v instanceof BottomInputView && gt.isLogOpen())
			((BottomInputView) v).setHiddenByLog(true);
	}

	/** Questions wait behind the open log, and are there again when it is closed */
	public void hideQuestionPanels(boolean hidden) {
		for (int i = 0; i < topView.getChildCount(); i++) {
			if (topView.getChildAt(i) instanceof BottomInputView)
				((BottomInputView) topView.getChildAt(i)).setHiddenByLog(hidden);
		}
	}

	/** @param topEdge where a panel with a question begins, in the window, or 0 when there is none, see GameTable.setPanel() */
	public void showPanel(int topEdge) {
		if (gt != null)
			gt.setPanel(topEdge);
	}

	/** @return whether the hand on the screen has any cards */
	public boolean hasCardsInHand() {
		return gt != null && gt.hasCardsInHand();
	}

	/** Closes panels like Lookout's: after Undo, Restart or Replay their question no longer exists. */
	private void closeQuestionPanels() {
		for (int i = topView.getChildCount() - 1; i >= 0; i--) {
			if (topView.getChildAt(i) instanceof BottomInputView)
				topView.removeViewAt(i);
		}
	}

	public void nosplash() {
		if (splash != null && !restoring)
			splash.setVisibility(View.INVISIBLE);
	}

	public void splash() {
		if (splash != null)
			splash.setVisibility(View.VISIBLE);
	}

	private void cannotContinue() {
		gotQuit = true; // the game ends now, so don't report a lost connection
		new AlertDialog.Builder(this).setMessage(R.string.cannot_continue)
				.setPositiveButton(android.R.string.ok, null)
				.setOnDismissListener(dialog -> finish()).show();
	}

	static final int MESSAGE_EVENT = 0;
	static final int MESSAGE_LOSTCONNECTION = 1;

	@Override
	public void debug(String s) {
		if (DEBUGGING)
			Log.d("CherryRealms", s);
	}

	/** Something the player has done, from the table. It goes to the person who has the device. */
	@Override
	public boolean handle(Event e) {
		mHandler.sendMessage(Message.obtain(mHandler, MESSAGE_EVENT, activeSeat, startGeneration, e));
		return true;
	}

	/** An event of the engine for the person in a seat. Comes from the threads of the connections. */
	private synchronized void schedule(Event e, int seat, int generation) {
		// The engine is a lot faster than the player can follow. SLEEP says how long an event stays.
		nextEvent = Math.max(nextEvent, SystemClock.uptimeMillis());
		if (e.t == EType.SLEEP) {
			if (seat == 0) // every seat gets the same events
				nextEvent += e.i;
		} else {
			mHandler.sendMessageAtTime(Message.obtain(mHandler, MESSAGE_EVENT, seat, generation, e), nextEvent);
		}
	}

	final Handler mHandler = new Handler(Looper.myLooper()) {
		@Override
		public void handleMessage(Message msg) {
			if (msg.arg2 != startGeneration)
				return; // from a game that has been left
			if (msg.what == MESSAGE_LOSTCONNECTION) {
				lostConnection();
				return;
			}
			if (msg.what != MESSAGE_EVENT)
				return;
			Event e = (Event) msg.obj;
			int seat = msg.arg1;
			debug("Handling message: " + e.toString());
			boolean ack = false;

			switch (e.t) {
			// FROM RADIO --
			// startup
			case NEWGAME:
				NewGame ng = e.o.ng;
				showTableBackground(); // a new game can have another one
				splash();

				saveLastCards(ng.cards, ng.druidBoons);
				gt.newGame(ng.cards, ng.players, ng.druidBoons, ng.wayOfTheMouseCard, ng.preset);
				gt.setPeople(getSeatNames());
				gameRunning = true;

				// for (int i=0; i < ng.cards.length - 1; i++) {
				// for (int j=i+1; j < ng.cards.length; j++) {
				// if (ng.cards[i].name.compareTo(ng.cards[j].name) > 0) {
				// MyCard mc = ng.cards[j];
				// ng.cards[j] = ng.cards[i];
				// ng.cards[i] = mc;
				// }
				// }
				// }
				/* TODO frr */
				// Event event = new
				// Event(Event.EType.CARDRANKING).setObject(new
				// EventObject(ng));
				// put(event);

				// PreferenceManager.getDefaultSharedPreferences(top).registerOnSharedPreferenceChangeListener(gt);
				break;

			// during game
			case CONTINUED: // all that happened before has been restored
				if (e.b && (seat > 0 || !restoring))
					break; // every seat says so, but the log comes from the first one, which can be the last to be ready
				restoring = false;
				if (!e.b) {
					cannotContinue();
					break;
				}
				GameRecord record = GameRecord.getCurrent();
				if (record != null)
					gt.setPlayTime(record.getPlayTime());
				// The settings could be changed in the meantime. If they are still open, onResume() takes care of it.
				if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED) && restartForAppearance())
					break;
				applyOptions();
				gt.finishRestoring();
				if (activeSeat > 0) // only now the table knows all names
					showSeat();
				nosplash();
				break;

			case CARDOBTAINED: // a player got a card
				if (seat == 0)
					e.setString(gt.cardObtained(e.i, e.s, e.isOld));
				setStatus(e, seat);
				break;

			case CARDTRASHED: // a player trashed a card
				if (seat == 0)
					e.setString(gt.cardTrashed(e.i, e.s, e.isOld));
				setStatus(e, seat);
				break;

			case CARDREVEALED: // a player revealed a card
				if (seat == 0)
					e.setString(gt.cardRevealed(e.i, e.s, e.o == null ? null : e.o.is, e.isOld));
				setStatus(e, seat);
				break;

			case STATUS: // RemotePlayer sent us the current status of the game,
							// which we update
				setStatus(e, seat);
				break;

			// RemotePlayer wants us to choose something and send the answer back
			case GETCARD:
			case GETOPTION:
			case GETBOOLEAN:
			case ORDERCARDS:
			case ARRANGECARDS:
				ask(e, seat);
				break;

			// FROM THE APP --
			case STARTGAME: // Sent from GameActivity to itself to start a game in VDomServer
				startGame(e);
				break;

			// Whenever the user made a choice and sent this to GameTable (or
			// various prompting dialogs), we receive it here.
			// and send it on to RemotePlayer
			case CARD:
			case CARDORDER:
			case CARDARRANGEMENT:
			case OPTION:
			case BOOLEAN:
				put(e);
				break;

			case ACHIEVEMENT: // got an achievement. Only the owner of the device collects them.
				if (seat == 0)
					gt.achieved(e.s);
				ack = true;
				break;

			case DEBUG: // write something to debug log
				debug(e.s);
				break;

			case DISCONNECT: // lost connection; sent by Comms
				if (!gotQuit && !stopped)
					lostConnection();
				break;

			case QUIT: // Server quit us
				gotQuit = true;
				disconnect();
				break;
			case GETSERVER:
				break;
			case KILLSENDER:
				break;
			case PING:
				break;
			case PONG:
				break;
			case SERVER:
				break;
			case SLEEP:
				break;
			case GAMEENDS: // the scores follow
				if (seat == 0)
					gt.showEnd();
				break;
			case Success:
				break;
			default:
				break;
			}
			if (ack && seat < seats.size() && seats.get(seat).comm != null)
				seats.get(seat).comm.put_ts(new Event(EType.Success));
		}
	};

	/**
	 * The log comes from the first seat. The cards on the table come from the person who has the device, the others
	 * are kept for when they get it.
	 */
	private void setStatus(Event e, int seat) {
		GameStatus gs = e.o.gs;
		if (gs.isFinal && !e.isOld)
			finalShown = true;
		if (seat > 0 && e.isOld)
			return; // only for the log
		if (seat < seats.size() && gs.myHand != null && !gs.isFinal)
			seats.get(seat).lastStatus = e;
		boolean board = seat == activeSeat && !e.isOld;
		gt.setStatus(gs, e.o.os, e, seat == 0, board);
		if (board && !gs.isFinal)
			showTurnInfo(gs);
	}

	/** Asks the person in a seat. If somebody else has the device, they pass it on first. */
	private void ask(Event question, int seat) {
		if (!inFront && (guestMode || !remoteNames.isEmpty()))
			GameNotifications.showWaiting(this, gt.isViewersTurn() ? R.string.waiting_turn : R.string.waiting_choice);
		if (seat != activeSeat && seat < seats.size()) {
			pendingQuestion = question;
			pendingSeat = seat;
			((TextView) findViewById(R.id.passDeviceText)).setText(getString(R.string.pass_device, seats.get(seat).name));
			gt.stopMovingCards();
			passCover.setVisibility(View.VISIBLE);
			passCoverShown = SystemClock.uptimeMillis();
			return;
		}
		showQuestion(question);
	}

	/** @return whether something hides the table: the device goes to another person, or the game is still loading */
	public boolean isCovered() {
		return passCover.getVisibility() == View.VISIBLE || splash != null && splash.getVisibility() == View.VISIBLE;
	}

	private void showQuestion(Event e) {
		switch (e.t) {
		case GETCARD: // choose a card and send an EType.CARD event back
			gt.selectCard(e.o.sco, e.s, e.i, e.b);
			break;
		case GETOPTION: // choose an option (like the old GETSTRING, but we have to figure out the strings first)
			gt.selectOption(e);
			break;
		case GETBOOLEAN:
			gt.selectBoolean(e.c, e.o.os);
			break;
		case ORDERCARDS:
			gt.orderCards(e.o.is);
			break;
		case ARRANGECARDS:
			gt.arrangeCards(e.c, e.o.is);
			break;
		default:
			break;
		}
	}

	/** The next person has the device: shows their cards and their question. */
	private void takeDevice() {
		if (SystemClock.uptimeMillis() - passCoverShown < 1000)
			return;
		passCover.setVisibility(View.GONE);
		Event question = pendingQuestion;
		if (question == null)
			return;
		pendingQuestion = null;
		activeSeat = pendingSeat;
		showSeat();
		showQuestion(question);
	}

	/** Shows the table as the person sees it who has the device now. */
	private void showSeat() {
		Seat seat = seats.get(activeSeat);
		gt.setViewer(seat.name);
		Event status = seat.lastStatus;
		if (status != null) {
			gt.setStatus(status.o.gs, status.o.os, status, false, true);
			showTurnInfo(status.o.gs);
		}
	}

	private ArrayList<String> getSeatNames() {
		ArrayList<String> names = new ArrayList<String>();
		for (Seat seat : seats)
			names.add(seat.name);
		return names;
	}

		/**
		 * Shows the actions, buys and coins the current player has left, and
		 * any effects that are active this turn.
		 */
		private void showTurnInfo(GameStatus gs) {

			String actions;
			if (gs.turnStatus[0] == 1)
				actions = top.getString(R.string.action_single, "" + gs.turnStatus[0]);
			else if (gs.turnStatus[0] == 0)
				actions = top.getString(R.string.action_zero, "" + gs.turnStatus[0]);
			else
				actions = top.getString(Strings.forNumber(gs.turnStatus[0], R.string.action_multiple, R.string.action_many), "" + gs.turnStatus[0]);
			String buys;
			if (gs.turnStatus[1] == 1)
				buys = top.getString(R.string.buy_single, "" + gs.turnStatus[1]);
			else if (gs.turnStatus[1] == 0)
				buys = top.getString(R.string.buy_zero, "" + gs.turnStatus[1]);
			else
				buys = top.getString(Strings.forNumber(gs.turnStatus[1], R.string.buy_multiple, R.string.buy_many), "" + gs.turnStatus[1]);

			// Only the coins; the potions have their own counter, see GameTable.setTurnInfo()
			String coinStr = "" + gs.turnStatus[2];

			List<String> durationAttacks = new ArrayList<String>();
			List<String> attackStates = new ArrayList<String>();
			List<String> hintStringParts = new ArrayList<String>();

			if (gs.swampHagAttacks == 1) {
				durationAttacks.add(top.getString(R.string.SwampHagAttacks_single, gs.swampHagAttacks));
			} else if (gs.swampHagAttacks >= 2) {
				durationAttacks.add(top.getString(R.string.SwampHagAttacks_multiple, gs.swampHagAttacks));
			}
			if (gs.hauntedWoodsAttacks) {
				durationAttacks.add(top.getString(R.string.HauntedWoodsAttacks));
			}
			if (gs.enchantressAttacks) {
				durationAttacks.add(top.getString(R.string.EnchantressAttacks));
			}
			if (gs.gatekeeperAttacks) {
				durationAttacks.add(top.getString(R.string.GatekeeperAttacks));
			}
			if (gs.corsairAttacks) {
				durationAttacks.add(top.getString(R.string.CorsairAttacks));
			}
			if (gs.blockadedCards != null && gs.blockadedCards.length > 0) {
				List<String> blockaded = new ArrayList<String>();
				for (int card : gs.blockadedCards)
					blockaded.add(GameTableViews.intToMyCard(card).name);
				durationAttacks.add(top.getString(R.string.BlockadeAttacks, TextUtils.join(", ", blockaded)));
			}
			if (gs.deluded) {
				attackStates.add(top.getString(R.string.DeludedStateEffect));
			}
			if (gs.envious) {
				attackStates.add(top.getString(R.string.EnviousStateEffect));
			}
			if (!durationAttacks.isEmpty())
				hintStringParts.add(TextUtils.join(", ", durationAttacks));
			if (!attackStates.isEmpty())
				hintStringParts.add(TextUtils.join(", ", attackStates));
			gt.setTurnInfo(gs.turnStatus[0], actions, gs.turnStatus[1], buys, coinStr, gs.potions, TextUtils.join("\n", hintStringParts));
		}

	private void saveLastCards(MyCard[] cards, List<Card> druidBoons) {
		SharedPreferences prefs;
		prefs = PreferenceManager.getDefaultSharedPreferences(top);
		SharedPreferences.Editor edit = prefs.edit();
		edit.putInt("LastCardCount", cards.length);

		int i = 0;
		for (MyCard c : cards) {
			// TODO: skip non-kingdom cards (but include shelters? &&
			// colony/plat && landmarks && events)
			edit.putString("LastCard" + i++, (c.isBane ? Game.BANE : "") + (c.isWayOfTheMouseCard ? Game.WAY_OF_THE_MOUSE : "") + (c.isObeliskCard ? Game.OBELISK : "") + (c.isBlackMarket ? Game.BLACKMARKET : "") + c.originalSafeName);
		}
		i = 0;
		if (druidBoons != null && druidBoons.size() > 0) {
			edit.putInt("LastDruidBoonCount", druidBoons.size());
			for (Card c : druidBoons) {
				edit.putString("LastDruidBoon" + i++, Game.DRUID_BOON + c.getSafeName());
			}
		} else {
			edit.putInt("LastDruidBoonCount", 0);
		}

		edit.commit();
	}

	private void disconnect() {
		Comms server = serverComm;
		if (server != null)
			server.stop();
		serverComm = null;
		for (Seat seat : seats) {
			if (seat.comm != null)
				seat.comm.stop();
		}
		gameRunning = false;
	}

	/** This should never happen, because the engine is a part of the app. But the game is saved, so just go on with it. */
	private void lostConnection() {
		if (guestMode) {
			guestLost();
			return;
		}
		disconnect();
		long now = SystemClock.elapsedRealtime();
		boolean again = lastLostConnection > 0 && now - lastLostConnection < 30000;
		lastLostConnection = now;
		if (!again && GameRecord.load(getSavedGame(this)) != null)
			recreate();
		else
			cannotContinue();
	}

	/** Sends the answer of the person who has the device. */
	private void put(Event e) {
		Comms comm = activeSeat < seats.size() ? seats.get(activeSeat).comm : null;
		if (comm == null)
			lostConnection();
		else
			comm.put_ts(e);
	}

	@Override
	public void sendErrorHandler(Exception e) {
		mHandler.sendMessage(Message.obtain(mHandler, MESSAGE_LOSTCONNECTION, 0, startGeneration));
	}

	/**
	 * Sends STARTGAME to the server, which starts the game and answers with GAMESTATS. Its free seats end with "||"
	 * and the port of their RemotePlayer. Every person takes one, and gets NEWGAME for HELLO with their name.
	 */
	private void startGame(Event start) {
		disconnect();
		gotQuit = false;
		final int generation = ++startGeneration;
		ArrayList<String> people = getPeople(start.o.ss);
		seats.clear();
		// In the order of the engine's seats: a Seat on this phone, or the name of a person on another phone
		final ArrayList<Object> joining = new ArrayList<Object>();
		for (String person : people) {
			if (remoteNames.contains(person)) {
				joining.add(person);
			} else {
				Seat seat = new Seat(seats.size(), person, generation);
				seats.add(seat);
				joining.add(seat);
			}
		}
		rememberNetworkGame(start.o.ss);
		if (!remoteNames.isEmpty())
			setUpHost();
		activeSeat = firstSeat < seats.size() ? firstSeat : 0;
		firstSeat = 0;
		pendingQuestion = null;
		passCover.setVisibility(View.GONE);
		new Thread(() -> {
			try {
				takeSeats(start, joining, generation);
			} catch (IOException e) {
				Log.w(TAG, "can't start the game", e);
				mHandler.sendMessage(Message.obtain(mHandler, MESSAGE_LOSTCONNECTION, 0, generation));
			}
		}, "TakeSeats").start();
	}

	/**
	 * A new network game is remembered with the names of the people on other phones, so that Continue opens the lobby
	 * for them; a game on this phone forgets it. A continued game keeps what it had.
	 */
	private void rememberNetworkGame(String[] command) {
		if (command.length > 0 && command[0].equals(GameRecord.CONTINUE))
			return;
		SharedPreferences.Editor edit = PreferenceManager.getDefaultSharedPreferences(this).edit();
		if (remoteNames.isEmpty())
			edit.remove(PREF_NETWORK_GUESTS);
		else
			edit.putString(PREF_NETWORK_GUESTS, android.text.TextUtils.join("|", remoteNames));
		edit.apply();
	}

	/** The names of the people on other phones of the saved game, or null if it is a game on this phone */
	public static ArrayList<String> getSavedNetworkGuests(Context context) {
		String names = PreferenceManager.getDefaultSharedPreferences(context).getString(PREF_NETWORK_GUESTS, "");
		if (names.isEmpty())
			return null;
		return new ArrayList<String>(Arrays.asList(names.split("\\|")));
	}

	static final String PREF_NETWORK_GUESTS = "network_guests";

	/** The host of a network game hears when the guests lose the connection, and finds their seats again */
	private void setUpHost() {
		HostSession host = NetPlay.host();
		if (host == null)
			return;
		host.setListener(new HostSession.Listener() {
			@Override
			public void onLobbyChanged() {
			}

			@Override
			public void onGuestLost(String name) {
				runOnUiThread(() -> {
					lostGuests.add(name);
					showNetworkNotice();
				});
			}

			@Override
			public void onGuestBack(String name) {
				runOnUiThread(() -> {
					if (lostGuests.remove(name))
						Toast.makeText(top, getString(R.string.network_guest_back, name), Toast.LENGTH_SHORT).show();
					showNetworkNotice();
				});
			}
		});
		host.setSeatFinder(this::findSeatOf);
	}

	/**
	 * @return the port of the seat that waits for this person on another phone, or 0. Straight from the engine: its
	 *         server's connection serves one client at a time, and the seats are being taken through it.
	 */
	private int findSeatOf(String name) {
		VDomServer server = VDomServer.me;
		return server == null ? 0 : server.getOpenSeat(name);
	}

	/** Stays on the table while someone's connection is lost: a short message would be missed while waiting */
	private void showNetworkNotice() {
		TextView notice = (TextView) findViewById(R.id.networkNotice);
		StringBuilder text = new StringBuilder();
		if (linkLost)
			text.append(getString(R.string.network_lost));
		for (String name : lostGuests)
			text.append(text.length() > 0 ? "\n" : "").append(getString(R.string.network_guest_lost, name));
		notice.setText(text);
		notice.setVisibility(text.length() > 0 && !stopped ? View.VISIBLE : View.GONE);
	}

	/** This phone is a guest: its one seat connects to GuestSession, which passes it on to the host's engine */
	private void startGuest() {
		GuestSession guest = NetPlay.guest();
		if (guest == null || guest.isEnded()) {
			finish();
			return;
		}
		guest.setListener(guestListener);
		Music.gameStarts(false);
		((TextView) findViewById(R.id.splashText)).setText(R.string.join_connecting); // not how to start a game
		gotQuit = false;
		int generation = ++startGeneration;
		seats.clear();
		seats.add(new Seat(0, guest.getName(), generation));
		activeSeat = 0;
		connectGuest(generation);
	}

	/** Connects the guest's seat, again and again until it works or the network game is over */
	private void connectGuest(final int generation) {
		new Thread(() -> {
			for (int attempt = 0; attempt < 600; attempt++) {
				if (generation != startGeneration)
					return;
				GuestSession guest = NetPlay.guest();
				if (guest == null || guest.isEnded())
					return;
				int port = guest.getLocalPort();
				if (port > 0) {
					try {
						Seat seat = seats.get(0);
						seat.comm = new Comms(seat, "localhost", port);
						seat.comm.put_ts(new Event(EType.HELLO).setString(seat.name).setBoolean(seats.size() == 1)); // alone on this phone?
						return;
					} catch (IOException e) {
						// try again
					}
				}
				SystemClock.sleep(1000);
			}
		}, "Guest seat").start();
	}

	/** The guest's connection has ended: while the network game goes on, it connects again and gets the whole table */
	private void guestLost() {
		if (!seats.isEmpty() && seats.get(0).comm != null)
			seats.get(0).comm.stop();
		gameRunning = false;
		GuestSession guest = NetPlay.guest();
		if (guest == null) {
			finish();
			return;
		}
		if (!guest.isEnded()) // otherwise the listener says why, see onEnded()
			connectGuest(startGeneration);
	}

	private final GuestSession.Listener guestListener = new GuestSession.Listener() {
		@Override
		public void onLobby(String hostName, String[] seats) {
		}

		@Override
		public void onRefused(String reason) {
		}

		@Override
		public void onGameStart() {
		}

		@Override
		public void onLinkLost() {
			runOnUiThread(() -> {
				linkLost = true;
				showNetworkNotice();
			});
		}

		@Override
		public void onLinkBack() {
			runOnUiThread(() -> {
				if (linkLost)
					Toast.makeText(top, R.string.network_back, Toast.LENGTH_SHORT).show();
				linkLost = false;
				showNetworkNotice();
			});
		}

		@Override
		public void onEnded(String reason) {
			NetPlay.guestDone();
			runOnUiThread(() -> {
				linkLost = false;
				showNetworkNotice();
				GameNotifications.hideWaiting(top);
				if (gotQuit || finalShown || isFinishing())
					return; // the game is over anyway
				gotQuit = true;
				new AlertDialog.Builder(top)
						.setMessage(GuestSession.ENDED_LOST.equals(reason) ? R.string.network_ended_lost : R.string.network_ended)
						.setPositiveButton(android.R.string.ok, null)
						.setOnDismissListener(dialog -> finish()).show();
			});
		}
	};

	/** Runs in its own thread, because the engine needs a moment for every seat. */
	private void takeSeats(Event start, List<Object> joining, int generation) throws IOException {
		Comms server = connectToServer();
		serverComm = server;
		try {
			server.put_ts(start);
			Event stats = server.doWait();
			Set<Integer> taken = new HashSet<Integer>();
			boolean afterRemote = false;
			for (Object person : joining) {
				// The next seat is made when the last one has been taken; someone on another phone can take a while
				long until = SystemClock.uptimeMillis() + (afterRemote ? REMOTE_SEAT_MS : 15000);
				int port;
				while ((port = findOpenSeat(stats, taken)) == 0 && SystemClock.uptimeMillis() < until) {
					if (generation != startGeneration)
						return;
					SystemClock.sleep(50);
					server.put_ts(new Event(EType.HELLO));
					stats = server.doWait();
				}
				if (port <= 0)
					throw new IOException("No seat for " + person);
				taken.add(port);
				if (generation != startGeneration)
					return;
				if (person instanceof String) {
					// A person on another phone: HostSession connects their game screen to this seat
					HostSession host = NetPlay.host();
					if (host == null)
						throw new IOException("The network game has ended");
					host.offerSeat((String) person, port);
					afterRemote = true;
					continue;
				}
				afterRemote = false;
				Seat seat = (Seat) person;
				seat.comm = new Comms(seat, "localhost", port);
				if (generation != startGeneration) {
					seat.comm.stop(); // the player has left in the meantime
					return;
				}
				seat.comm.put_ts(new Event(EType.HELLO).setString(seat.name).setBoolean(seats.size() == 1)); // alone on this phone?
				try {
					if (!seat.joined.await(15, TimeUnit.SECONDS))
						throw new IOException("No answer for " + seat.name);
				} catch (InterruptedException e) {
					throw new IOException(e);
				}
			}
		} finally {
			server.stop();
			if (serverComm == server)
				serverComm = null;
		}
	}

	/** The server can have been started again a moment ago, after the last game. */
	private Comms connectToServer() throws IOException {
		IOException error = null;
		for (int attempt = 0; attempt < 20; attempt++) {
			try {
				return new Comms(serverHandler, "localhost", VDomServer.me.getPort());
			} catch (IOException e) {
				error = e;
			} catch (RuntimeException e) {
				error = new IOException(e);
			}
			SystemClock.sleep(100);
		}
		throw error;
	}

	/** @return the port of a free seat, 0 if there is none yet, or -1 if the game hasn't started */
	private static int findOpenSeat(Event stats, Set<Integer> taken) {
		if (stats == null || stats.t != EType.GAMESTATS || !stats.b || stats.o == null || stats.o.ss == null)
			return -1;
		for (String seat : stats.o.ss) {
			int separator = seat.indexOf("||");
			if (separator >= 0) {
				int port = Integer.parseInt(seat.substring(separator + 2));
				if (!taken.contains(port))
					return port;
			}
		}
		return 0;
	}

	private void startNewGame() {
		Intent i = new Intent(this, StartGameActivity.class);
		if (getIntent().hasExtra("cards")) {
			i.putExtras(getIntent());
		}
		activityResultLauncher.launch(i);
	}
}
