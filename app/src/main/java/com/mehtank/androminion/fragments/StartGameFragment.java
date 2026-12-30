package com.mehtank.androminion.fragments;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Collections;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.AdapterView.OnItemSelectedListener;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.ToggleButton;
import com.mehtank.androminion.util.Editions;
import com.mehtank.androminion.util.ExpansionIcons;
import com.mehtank.androminion.util.ExpansionTexts;
import androidx.core.widget.TextViewCompat;
import android.graphics.drawable.Drawable;
import android.widget.AdapterView.OnItemClickListener;
import android.widget.GridView;

import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.core.widget.ImageViewCompat;

import com.mehtank.androminion.R;
import com.mehtank.androminion.netplay.NetPlay;
import com.mehtank.androminion.activities.GameActivity;
import com.mehtank.androminion.ui.Strings;
import com.mehtank.androminion.ui.CardView;
import com.mehtank.androminion.ui.DragList;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.GameOptions;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.api.GameType;
import com.vdom.core.CardSet;
import com.vdom.core.Cards;
import com.vdom.core.Expansion;
import com.vdom.core.Game;
import com.vdom.core.Player;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.GameRecord;
import com.vdom.core.RandomKingdom;
import com.vdom.core.RemotePlayer;
import com.vdom.core.Type;

public class StartGameFragment extends Fragment implements OnClickListener, OnItemSelectedListener {
	private static final String TAG = "StartGameFragment";

	private static final String PLAT_COLONY_PREF = "platinumColonyChance";
	private static final String SHELTERS_PREF = "sheltersChance";
	private static final String RANDOM_ALL_CARDS_PREF = "randomAllCards";
	/** How many Events, Projects, Landmarks and Ways together. ThisApplication brings the choices of older versions here. */
	private static final String RANDOM_NUM_SIDEWAYS_CARDS_PREF = "randomNumSidewaysCards";
	private static final String RANDOM_USE_SET_PREFIX = "randomUse";
	private static final String RANDOM_PLAYERS = "randomPlayers";
	/** How many players a game with random ones can have, e.g. "2,3,4": one of them is drawn. Until 12.3b, there were chances instead. */
	private static final String RANDOM_PLAYER_NUMBERS = "randomPlayerNumbers", PROBABILITY_PLAYERS_PREFIX = "probabilityPlayers";
	private static final int MIN_PLAYERS = 2, MAX_PLAYERS = 6;
	private static final int DEFAULT_SIDEWAYS = 2;
	private static final int KINGDOM_SIZE = 10;

	// Views
	View mView;

	Spinner mCardsetSpinner;
	Spinner mPresetSpinner;
	/** Presets are chosen in two steps: a group, which is an expansion or the favourites, then one of its presets */
	Spinner mPresetGroupSpinner;
	ImageButton mFavoriteButton;
	View mPresetChoice;
	private static final String FAVORITES = "favorites";
	private static final String FAVORITES_PREF = "favoritePresets";
	/** The presets that can be played with the editions chosen in the settings, in their usual order */
	private final ArrayList<GameType> mPresets = new ArrayList<GameType>();
	/** What each of them is listed under, see Editions.getPresetExpansions() */
	private final HashMap<GameType, List<Expansion>> mPresetExpansions = new HashMap<GameType, List<Expansion>>();
	/** The groups in the first list: FAVORITES or the name of an expansion */
	private final ArrayList<String> mPresetGroups = new ArrayList<String>();
	private ArrayAdapter<String> mPresetGroupAdapter;
	private ArrayAdapter<GameTypeItem> mPresetAdapter;
	private String mPresetGroup;
	LinearLayout mRandomOptionsLayout;
	TextView mGameCards;
	/** What the expansion of the preset is about, with its name above it */
	private View mPresetExpansion;
	private TextView mPresetExpansionName, mPresetExpansionText;
	/** The cards of a custom game, shown before it starts, or null */
	private RandomKingdom mRandomKingdom;
	/** The arguments mRandomKingdom was drawn with */
	private ArrayList<String> mRandomArgs;
	/** False while the page is built: the choices of a custom game aren't all there yet */
	private boolean mOptionsReady;
	private View mRandomPreviewButtons;
	/** The extras of a custom game: how many Events and the like, and whether Platinum and Shelters are in it */
	private RadioGroup mSidewaysChoice, mPlatColonyChoice, mSheltersChoice;
	private TextView mExpansionsTitle;
	/** The buttons of the expansions that a custom game can use */
	Map<Expansion, ToggleButton> completeSets;
	/** The list of players or random ones, and how many those can be: the buttons for MIN_PLAYERS to MAX_PLAYERS */
	private RadioGroup mPlayersChoice;
	private ViewGroup mPlayerNumbers;
	private PlayerSeats mSeats;

	private CardGroup mPresetCards;
	private CardGroup mPresetExtras;
	private View mPresetCardsGrid;
	private View mPresetExtrasGrid;

	Button mStartGame;

	/** The game type comes first, then the players */
	private static final String PAGE_STATE = "page";
	private boolean mOnPlayersPage;
	private OnBackPressedCallback mBackToGameType;

	// Options & Co
	SharedPreferences mPrefs;
	private String mBasis;
	/** The cards for the game, as the start command has them, and those of them to show, e.g. for a past game of the history */
	public static final String EXTRA_CARDS = "cards", EXTRA_SHOWN = "shownCards";
	String[] mCardsPassOnStartup;
	private final List<Card> mGivenCards = new ArrayList<Card>();
	private String mGivenCardsName;

	// TODO: find a better solution for these
	public static final String HUMANPLAYER = "Human Player";
	/**
	 * How strong the computer players are, 1 to 5 stars: from a round robin of 2517 two-player games among all ten, both
	 * seating orders, random Kingdoms from all sets with Events and the like (2026-12-22). Win rates: Vera 63%,
	 * Otto 61%, Bill 61%, Drew 57%, Sarah 55%, Earl 53%, Patrick 45%, Gus 42%, Bakula 32%, Mary 29%.
	 * Stars: 60% and more 5, from 55% 4, from 48% 3, from 40% 2, below 1.
	 */
	private static final Map<String, Integer> STRENGTH = new HashMap<String, Integer>();
	/** How each computer player plays, one line under its name in the list */
	private static final Map<String, Integer> STYLE = new HashMap<String, Integer>();
	static {
		STRENGTH.put("Vera (AI)", 5);
		STRENGTH.put("Otto (AI)", 5);
		STRENGTH.put("Bill (AI)", 5);
		STRENGTH.put("Drew (AI)", 4);
		STRENGTH.put("Sarah (AI)", 4);
		STRENGTH.put("Earl (AI)", 3);
		STRENGTH.put("Patrick (AI)", 2);
		STRENGTH.put("Gus (AI)", 2);
		STRENGTH.put("Bakula (AI)", 1);
		STRENGTH.put("Mary (AI)", 1);
		STYLE.put("Sarah (AI)", R.string.ai_style_sarah);
		STYLE.put("Drew (AI)", R.string.ai_style_drew);
		STYLE.put("Earl (AI)", R.string.ai_style_earl);
		STYLE.put("Patrick (AI)", R.string.ai_style_patrick);
		STYLE.put("Mary (AI)", R.string.ai_style_mary);
		STYLE.put("Bakula (AI)", R.string.ai_style_bakula);
		STYLE.put("Bill (AI)", R.string.ai_style_bill);
		STYLE.put("Vera (AI)", R.string.ai_style_vera);
		STYLE.put("Otto (AI)", R.string.ai_style_otto);
		STYLE.put("Gus (AI)", R.string.ai_style_gus);
	}

	/** @return whether this is a computer player with stars, e.g. "Earl (AI)" */
	public static boolean hasStrength(String player) {
		return STRENGTH.containsKey(player);
	}

	/** @return e.g. "Earl ★★★★☆" for "Earl (AI)" */
	public static String getStrengthLabel(String player) {
		int stars = STRENGTH.get(player);
		StringBuilder label = new StringBuilder(player.replace(" (AI)", "")).append("  ");
		for (int i = 1; i <= 5; i++)
			label.append(i <= stars ? '\u2605' : '\u2606');
		return label.toString();
	}

	public static final String[] PLAYERTYPES = { "Drew (AI)", "Earl (AI)", "Mary (AI)", "Bakula (AI)", "Sarah (AI)", "Patrick (AI)",
			"Bill (AI)", "Vera (AI)", "Otto (AI)", "Gus (AI)", Player.RANDOM_AI, };

	/** The computer players in the players' picker, the hardest first: by stars, then by the win rates above */
	private static final String[] BY_STRENGTH = { "Vera (AI)", "Otto (AI)", "Bill (AI)", "Drew (AI)", "Sarah (AI)",
			"Earl (AI)", "Patrick (AI)", "Gus (AI)", "Bakula (AI)", "Mary (AI)" };

	/** @return how a player's choice is shown, e.g. "Earl ★★★☆☆" or "Local" */
	private String playerLabel(String item) {
		if (Player.RANDOM_AI.equals(item))
			return getString(R.string.random_players);
		if (HUMANPLAYER.equals(item))
			return getString(R.string.player_person);
		if (NetPlay.NETWORK_PLAYER.equals(item))
			return getString(R.string.player_network_person);
		if (STRENGTH.containsKey(item))
			return getStrengthLabel(item);
		return item;
	}

	/** @return how a computer player plays, or null */
	private String playerDescription(String item) {
		Integer text = STYLE.get(item);
		return text == null ? null : getString(text);
	}

	private PlayerSeats newSeats(DragList list) {
		ArrayList<String> computers = new ArrayList<String>(Arrays.asList(BY_STRENGTH));
		computers.add(Player.RANDOM_AI);
		return new PlayerSeats(list, mView.findViewById(R.id.seatsHint), new PlayerPickerDialog.Choices() {
			@Override
			public String label(String item) {
				return playerLabel(item);
			}

			@Override
			public String description(String item) {
				return playerDescription(item);
			}
		}, computers, Arrays.asList(HUMANPLAYER, NetPlay.NETWORK_PLAYER));
	}

	/** Seats of other people on this device are HUMANPLAYER, this and their name */
	public static final String PERSON_PREFIX = HUMANPLAYER + ":";

	enum TypeOptions {
		/** a custom game: its cards are drawn from the chosen expansions */ RANDOM, PRESET, /** no longer offered, but it can be in the settings of an older version */ LAST, SPECIFIED
	};

	TypeOptions mGameType;

	private static class GameTypeItem {
		private final GameType gameType;
		private final String displayString;

		public GameTypeItem(GameType gameType, String displayString) {
			this.gameType = gameType;
			this.displayString = displayString;
		}

		public GameType getGameType() {
			return gameType;
		}

		@Override
		public boolean equals(Object o) {
			if (!(o instanceof GameTypeItem))
				return false;
			return gameType.equals(((GameTypeItem) o).getGameType());
		}

		@Override
		public String toString() {
			return displayString;
		}
	}

	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
		com.mehtank.androminion.ui.Strings.initContext(getActivity());

		mView = inflater.inflate(R.layout.fragment_startgame, null);

		mCardsetSpinner = (Spinner) mView.findViewById(R.id.spinnerCardset);
		mCardsetSpinner.setOnItemSelectedListener(this);
		mPresetSpinner = (Spinner) mView.findViewById(R.id.spinnerPreset);
		mPresetGroupSpinner = (Spinner) mView.findViewById(R.id.spinnerPresetExpansion);
		mFavoriteButton = (ImageButton) mView.findViewById(R.id.presetFavorite);
		mPresetChoice = mView.findViewById(R.id.presetChoice);

		mRandomOptionsLayout = (LinearLayout) mView.findViewById(R.id.linearLayoutRandomOptions);

		mSidewaysChoice = (RadioGroup) mView.findViewById(R.id.choiceSideways);
		mPlatColonyChoice = (RadioGroup) mView.findViewById(R.id.choicePlatinumColony);
		mSheltersChoice = (RadioGroup) mView.findViewById(R.id.choiceShelters);
		mExpansionsTitle = (TextView) mView.findViewById(R.id.expansionsTitle);
		mView.findViewById(R.id.butAllExpansions).setOnClickListener(v -> selectExpansions(true));
		mView.findViewById(R.id.butNoExpansion).setOnClickListener(v -> selectExpansions(false));

		mGameCards = (TextView) mView.findViewById(R.id.gameCards);
		mPresetExpansion = mView.findViewById(R.id.presetExpansion);
		mPresetExpansionName = (TextView) mView.findViewById(R.id.presetExpansionName);
		mPresetExpansionText = (TextView) mView.findViewById(R.id.presetExpansionText);
		mRandomPreviewButtons = mView.findViewById(R.id.randomPreviewButtons);
		mView.findViewById(R.id.butNewCards).setOnClickListener(v -> {
			if (mRandomKingdom != null) {
				mRandomKingdom.draw();
				showRandomPreview();
			}
		});

		mPlayersChoice = (RadioGroup) mView.findViewById(R.id.choicePlayers);
		int side = (int) (10 * getResources().getDisplayMetrics().density); // long names take two lines
		for (int i = 0; i < mPlayersChoice.getChildCount(); i++)
			mPlayersChoice.getChildAt(i).setPadding(side, 0, side, 0);
		mPlayerNumbers = (ViewGroup) mView.findViewById(R.id.randomPlayerNumbers);

		// Init prefs
		mPrefs = PreferenceManager.getDefaultSharedPreferences(getActivity());

		completeSets = new LinkedHashMap<Expansion, ToggleButton>();
		completeSets.put(Editions.get(getActivity(), Expansion.Base), (ToggleButton) mView.findViewById(R.id.toggleButtonBaseSet));
		completeSets.put(Editions.get(getActivity(), Expansion.Intrigue), (ToggleButton) mView.findViewById(R.id.toggleButtonIntrigue));
		completeSets.put(Editions.get(getActivity(), Expansion.Seaside), (ToggleButton) mView.findViewById(R.id.toggleButtonSeaside));
		completeSets.put(Expansion.Alchemy, (ToggleButton) mView.findViewById(R.id.toggleButtonAlchemy));
		completeSets.put(Editions.get(getActivity(), Expansion.Prosperity), (ToggleButton) mView.findViewById(R.id.toggleButtonProsperity));
		completeSets.put(Expansion.Cornucopia, (ToggleButton) mView.findViewById(R.id.toggleButtonCornucopia));
		completeSets.put(Expansion.Hinterlands, (ToggleButton) mView.findViewById(R.id.toggleButtonHinterlands));
		completeSets.put(Expansion.DarkAges, (ToggleButton) mView.findViewById(R.id.toggleButtonDarkAges));
		completeSets.put(Expansion.Guilds, (ToggleButton) mView.findViewById(R.id.toggleButtonGuilds));
		completeSets.put(Expansion.Adventures, (ToggleButton) mView.findViewById(R.id.toggleButtonAdventures));
		completeSets.put(Expansion.Empires, (ToggleButton) mView.findViewById(R.id.toggleButtonEmpires));
		completeSets.put(Expansion.Nocturne, (ToggleButton) mView.findViewById(R.id.toggleButtonNocturne));
		completeSets.put(Expansion.Renaissance, (ToggleButton) mView.findViewById(R.id.toggleButtonRenaissance));
		completeSets.put(Expansion.Menagerie, (ToggleButton) mView.findViewById(R.id.toggleButtonMenagerie));
		completeSets.put(Expansion.Promo, (ToggleButton) mView.findViewById(R.id.toggleButtonPromo));
		for (Map.Entry<Expansion, ToggleButton> set : completeSets.entrySet())
			showIcon(set.getValue(), set.getKey());

		// TODO: Set listeners for top spinner

		mStartGame = (Button) mView.findViewById(R.id.butStart);
		mStartGame.setOnClickListener(new OnClickListener() {
			@Override
			public void onClick(View v) {
				if (mOnPlayersPage)
					askBeforeReplacing();
				else
					showPage(true);
			}
		});
		mView.findViewById(R.id.butBack).setOnClickListener(new OnClickListener() {
			@Override
			public void onClick(View v) {
				showPage(false);
			}
		});
		mBackToGameType = new OnBackPressedCallback(false) {
			@Override
			public void handleOnBackPressed() {
				SoundEffects.back(requireContext());
				showPage(false);
			}
		};
		requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), mBackToGameType);

		mPresetCards = newCardGrid(R.id.presetCards, CardView.getSmallPileLayout(getActivity(), false));
		mPresetCardsGrid = mView.findViewById(R.id.presetCards);
		mPresetExtras = newCardGrid(R.id.presetExtras, CardView.getWideLayout(getActivity()));
		mPresetExtrasGrid = mView.findViewById(R.id.presetExtras);
		mPresetCardsGrid.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
			if (right - left != oldRight - oldLeft)
				v.post(this::arrangeExtras);
		});

		mBasis = getBasis();

		// Fill cardset spinner with values
		ArrayList<String> cardspinnerlist = new ArrayList<String>();
		cardspinnerlist.add(getResources().getString(R.string.game_type_random));
		cardspinnerlist.add(getResources().getString(R.string.game_type_preset));
		if (getArguments() != null && getArguments().containsKey(EXTRA_CARDS)) {
			mCardsPassOnStartup = getArguments().getStringArray(EXTRA_CARDS);
			String[] shown = getArguments().getStringArray(EXTRA_SHOWN);
			mGivenCardsName = getString(shown != null ? R.string.game_type_past : R.string.game_type_specified);
			cardspinnerlist.add(mGivenCardsName);
			mGivenCards.clear();
			for (String name : shown != null ? shown : new String[0]) {
				if (Cards.cardNameToCard.containsKey(name))
					mGivenCards.add(Cards.cardNameToCard.get(name));
			}
			mGameType = TypeOptions.SPECIFIED;
		} else {
			mGameType = TypeOptions.valueOf(mPrefs.getString("gameType", TypeOptions.PRESET.name()));
			// "Last played" is no longer a game type: Replay, in the game's menu and after a game, does the same
			if (mGameType == TypeOptions.LAST)
				mGameType = TypeOptions.PRESET;
		}

		ArrayAdapter<String> cardsetAdapter = createArrayAdapter(cardspinnerlist);
		mCardsetSpinner.setAdapter(cardsetAdapter);

		// Change preselected Radio button / spinner value
		switch (mGameType) {
		case RANDOM:
			mCardsetSpinner.setSelection(cardspinnerlist.indexOf(getResources().getString(R.string.game_type_random)));
			break;
		case PRESET:
			mCardsetSpinner.setSelection(cardspinnerlist.indexOf(getResources().getString(R.string.game_type_preset)));
			break;
		case SPECIFIED:
			mCardsetSpinner.setSelection(cardspinnerlist.indexOf(mGivenCardsName));
			break;
		}

		// Fill card set spinners
		setUpPresets();

		// The choices of the last custom game
		boolean all = mPrefs.getBoolean(RANDOM_ALL_CARDS_PREF, true);
		for (Expansion set : completeSets.keySet())
			completeSets.get(set).setChecked(all || mPrefs.getBoolean(getUsePref(set), isChosenInOtherEdition(set)));
		int sideways = Math.max(0, Math.min(DEFAULT_SIDEWAYS, mPrefs.getInt(RANDOM_NUM_SIDEWAYS_CARDS_PREF, DEFAULT_SIDEWAYS)));
		check(mSidewaysChoice, sideways);
		check(mPlatColonyChoice, chanceToPos(mPrefs.getInt(PLAT_COLONY_PREF, -1)));
		check(mSheltersChoice, chanceToPos(mPrefs.getInt(SHELTERS_PREF, -1)));

		check(mPlayersChoice, mPrefs.getBoolean(RANDOM_PLAYERS, false) ? 1 : 0);
		List<String> numbers = Arrays.asList(getPlayerNumbersPref().split(","));
		for (int i = 0; i < mPlayerNumbers.getChildCount(); i++)
			((ToggleButton) mPlayerNumbers.getChildAt(i)).setChecked(numbers.contains(String.valueOf(MIN_PLAYERS + i)));

		initListeners();

		mSeats = newSeats((DragList) mView.findViewById(R.id.seats));

		mOptionsReady = true; // now all options have their values
		updateVisibility();
		updatePlayersVisibility();
		showPage(savedInstanceState != null && savedInstanceState.getBoolean(PAGE_STATE));

		return mView;
	}

	@Override
	public void onViewStateRestored(Bundle savedInstanceState) {
		super.onViewStateRestored(savedInstanceState);
		updateVisibility(); // some check boxes have been restored
		updatePlayersVisibility();
	}

	/** @return something that changes when this page has to be built again, because other cards can be chosen */
	private String getBasis() {
		StringBuilder basis = new StringBuilder();
		for (Expansion expansion : new Expansion[] { Expansion.Base, Expansion.Intrigue, Expansion.Seaside, Expansion.Prosperity })
			basis.append(Editions.get(getActivity(), expansion));
		for (int i = 0; i < mPrefs.getInt("LastCardCount", 0); i++)
			basis.append(mPrefs.getString("LastCard" + i, ""));
		return basis.toString();
	}

	/** On tablets, this page stays next to the menu while a game is played or the settings are changed. */
	public boolean isOutdated() {
		return mPrefs != null && !getBasis().equals(mBasis);
	}

	@Override
	public void onSaveInstanceState(Bundle outState) {
		super.onSaveInstanceState(outState);
		outState.putBoolean(PAGE_STATE, mOnPlayersPage);
	}

	private void showPage(boolean players) {
		mOnPlayersPage = players;
		mBackToGameType.setEnabled(players);
		mView.findViewById(R.id.pageGameType).setVisibility(players ? View.GONE : View.VISIBLE);
		mView.findViewById(R.id.pagePlayers).setVisibility(players ? View.VISIBLE : View.GONE);
		mView.findViewById(R.id.butBack).setVisibility(players ? View.VISIBLE : View.GONE);
		mView.findViewById(R.id.startGameScroll).scrollTo(0, 0);
		mStartGame.setText(players ? R.string.start_game : R.string.next_button);

		// Either the activity shows the title of the page, or the page itself
		boolean shown = ((OnStartGameListener) getActivity()).showPageTitle(players ? R.string.select_players : R.string.select_gametype);
		mView.findViewById(R.id.titleGameType).setVisibility(shown ? View.GONE : View.VISIBLE);
		mView.findViewById(R.id.titlePlayers).setVisibility(shown ? View.GONE : View.VISIBLE);
	}

	/** There is only one unfinished game, and a new one takes its place. */
	private void askBeforeReplacing() {
		if (!namesAreRight())
			return;
		GameRecord game = GameRecord.load(GameActivity.getSavedGame(getActivity()));
		if (game == null) {
			onClick(mStartGame);
			return;
		}
		new AlertDialog.Builder(getActivity())
				.setMessage(getString(R.string.replace_game, "" + game.getTurn()))
				.setPositiveButton(R.string.start_game, (dialog, button) -> onClick(mStartGame))
				.setNegativeButton(android.R.string.cancel, null)
				.setOnCancelListener(dialog -> SoundEffects.back(getActivity()))
				.show();
	}

	private boolean namesAreRight() {
		return hasRandomPlayers() || mSeats.checkNames();
	}

	/** @return false if this already is the first page */
	public boolean goBack() {
		if (!mOnPlayersPage)
			return false;
		showPage(false);
		return true;
	}

	private CardGroup newCardGrid(int id, CardGroup.Layout layout) {
		CardGroup cards = new CardGroup(getActivity(), false).setLayout(layout);
		GridView grid = (GridView) mView.findViewById(id);
		grid.setAdapter(cards);
		SoundEffects.noPhoneSound(grid);
		grid.setOnItemClickListener(new OnItemClickListener() {
			@Override
			public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
				if (mGameType == TypeOptions.RANDOM && mRandomKingdom != null) {
					// A custom game: the card is swapped for another one
					SoundEffects.click(requireContext());
					mRandomKingdom.swap(Cards.cardNameToCard.get(((CardView.CardState) cards.getItem(position)).c.originalSafeName));
					showRandomPreview();
				} else {
					((CardView) view).onLongClick(view); // shows the details
				}
			}
		});
		grid.setOnItemLongClickListener((parent, view, position, rowId) -> ((CardView) view).onLongClick(view));
		return cards;
	}

	/** Fills the two lists of presets and chooses the preset of the last game. */
	private void setUpPresets() {
		mPresets.clear();
		mPresetExpansions.clear();
		for (GameType type : GameType.values()) {
			if (type == GameType.Specified || type.name().startsWith("Random") || type.getExpansions().isEmpty())
				continue;
			List<Expansion> expansions = Editions.getPresetExpansions(getActivity(), type);
			if (expansions == null)
				continue;
			mPresets.add(type);
			mPresetExpansions.put(type, expansions);
		}
		// The expansions of the presets, each with its symbol
		mPresetGroupAdapter = new ArrayAdapter<String>(getActivity(), android.R.layout.simple_spinner_item, new ArrayList<String>()) {
			@Override
			public View getView(int position, View convertView, ViewGroup parent) {
				return withIcon(super.getView(position, convertView, parent), position);
			}

			@Override
			public View getDropDownView(int position, View convertView, ViewGroup parent) {
				return withIcon(super.getDropDownView(position, convertView, parent), position);
			}

			private View withIcon(View view, int position) {
				if (view instanceof TextView && position < mPresetGroups.size()) {
					TextView text = (TextView) view;
					String group = mPresetGroups.get(position);
					Drawable icon = FAVORITES.equals(group) ? null : ExpansionIcons.get(getActivity(), Expansion.valueOf(group), 18);
					if (icon != null)
						icon.setTint(text.getCurrentTextColor());
					text.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
					text.setCompoundDrawablePadding((int) (8 * getResources().getDisplayMetrics().density));
				}
				return view;
			}
		};
		mPresetGroupAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
		mPresetGroupSpinner.setAdapter(mPresetGroupAdapter);
		final int muted = getThemeColor(R.attr.tableMutedTextColor);
		mPresetAdapter = new ArrayAdapter<GameTypeItem>(getActivity(), android.R.layout.simple_spinner_item, new ArrayList<GameTypeItem>()) {
			@Override
			public View getView(int position, View convertView, ViewGroup parent) {
				return muteExpansions((TextView) super.getView(position, convertView, parent), muted);
			}

			@Override
			public View getDropDownView(int position, View convertView, ViewGroup parent) {
				return muteExpansions((TextView) super.getDropDownView(position, convertView, parent), muted);
			}
		};
		mPresetAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
		mPresetSpinner.setAdapter(mPresetAdapter);

		String defaultGameType = Editions.get(getActivity(), Expansion.Base) == Expansion.Base ? "FirstGame" : "FirstGame2";
		GameType preset;
		try {
			preset = GameType.valueOf(mPrefs.getString("presetPref", defaultGameType));
		} catch (IllegalArgumentException e) {
			preset = GameType.valueOf(defaultGameType);
		}
		if (!mPresets.contains(preset)) // the editions have been changed in the meantime
			preset = mPresets.get(0);
		showPresetGroups();
		String group = mPrefs.getString("presetGroup", null);
		if (!mPresetGroups.contains(group) || !getPresetsOf(group).contains(preset))
			group = getMainGroup(preset);
		selectPresetGroup(group, preset);

		mPresetGroupSpinner.setOnItemSelectedListener(new OnItemSelectedListener() {
			@Override
			public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
				String group = mPresetGroups.get(position);
				if (!group.equals(mPresetGroup))
					selectPresetGroup(group, getSelectedPreset());
			}

			@Override
			public void onNothingSelected(AdapterView<?> parent) {
			}
		});
		mPresetSpinner.setOnItemSelectedListener(new OnItemSelectedListener() {
			@Override
			public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
				showPreset();
			}

			@Override
			public void onNothingSelected(AdapterView<?> parent) {
			}
		});
		mFavoriteButton.setOnClickListener(v -> toggleFavorite());
	}

	/** Shows the other expansions of a preset, after its name, less bright than the name. See getPresetLabel(). */
	private static TextView muteExpansions(TextView view, int color) {
		String label = view.getText().toString();
		int expansions = label.indexOf("  ");
		if (expansions > 0) {
			SpannableString text = new SpannableString(label);
			text.setSpan(new ForegroundColorSpan(color), expansions, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
			view.setText(text);
		}
		return view;
	}

	/** The first list: the favourites, if there are any, and the expansions with their number of presets */
	private void showPresetGroups() {
		mPresetGroups.clear();
		ArrayList<String> labels = new ArrayList<String>();
		int favorites = getPresetsOf(FAVORITES).size();
		if (favorites > 0) {
			mPresetGroups.add(FAVORITES);
			labels.add("\u2605 " + getString(R.string.favorite_presets) + " (" + favorites + ")");
		}
		for (Expansion expansion : Expansion.values()) {
			int count = getPresetsOf(expansion.name()).size();
			if (count == 0)
				continue;
			mPresetGroups.add(expansion.name());
			labels.add(Strings.getExpansionName(expansion) + " (" + count + ")");
		}
		mPresetGroupAdapter.clear();
		mPresetGroupAdapter.addAll(labels);
	}

	/**
	 * @return the presets of a group. Those of only this expansion come first, then the ones with other expansions,
	 *         in the order the other expansions came out.
	 */
	private List<GameType> getPresetsOf(String group) {
		ArrayList<GameType> alone = new ArrayList<GameType>();
		if (FAVORITES.equals(group)) {
			Set<String> favorites = getFavorites();
			for (GameType type : mPresets) {
				if (favorites.contains(type.name()))
					alone.add(type);
			}
			return alone;
		}
		final Expansion expansion = Expansion.valueOf(group);
		ArrayList<GameType> mixed = new ArrayList<GameType>();
		for (GameType type : mPresets) {
			List<Expansion> expansions = mPresetExpansions.get(type);
			if (expansions.contains(expansion))
				(expansions.size() == 1 ? alone : mixed).add(type);
		}
		Collections.sort(mixed, (a, b) -> getFirstOtherExpansion(a, expansion) - getFirstOtherExpansion(b, expansion));
		alone.addAll(mixed);
		return alone;
	}

	private int getFirstOtherExpansion(GameType type, Expansion expansion) {
		int first = Integer.MAX_VALUE;
		for (Expansion other : mPresetExpansions.get(type)) {
			if (other != expansion)
				first = Math.min(first, other.ordinal());
		}
		return first;
	}

	/** @return the group of a preset that isn't a favourite: its newest expansion, e.g. Seaside for Base and Seaside */
	private String getMainGroup(GameType type) {
		return Collections.max(mPresetExpansions.get(type)).name();
	}

	/** @return e.g. "Reach for Tomorrow + Base" in the group Seaside, "Reach for Tomorrow · Base + Seaside" in the favourites */
	private String getPresetLabel(GameType type, String group) {
		ArrayList<Expansion> others = new ArrayList<Expansion>(mPresetExpansions.get(type));
		boolean favorites = FAVORITES.equals(group);
		if (!favorites)
			others.remove(Expansion.valueOf(group));
		Collections.sort(others);
		StringBuilder label = new StringBuilder(Strings.getGameTypeName(type));
		for (int i = 0; i < others.size(); i++)
			label.append(i > 0 ? " + " : favorites ? "  \u00b7 " : "  + ").append(Strings.getExpansionName(others.get(i)));
		return label.toString();
	}

	private void selectPresetGroup(String group, GameType preset) {
		mPresetGroup = group;
		List<GameType> presets = getPresetsOf(group);
		mPresetAdapter.clear();
		for (GameType type : presets)
			mPresetAdapter.add(new GameTypeItem(type, getPresetLabel(type, group)));
		mPresetSpinner.setSelection(Math.max(0, presets.indexOf(preset)));
		mPresetGroupSpinner.setSelection(mPresetGroups.indexOf(group));
		showPreset();
	}

	private GameType getSelectedPreset() {
		GameTypeItem item = (GameTypeItem) mPresetSpinner.getSelectedItem();
		return item == null ? null : item.gameType;
	}

	/** Shows the cards of the chosen preset, and whether it is a favourite. */
	private void showPreset() {
		GameType preset = getSelectedPreset();
		if (preset == null)
			return;
		showExpansionText(Expansion.valueOf(FAVORITES.equals(mPresetGroup) ? getMainGroup(preset) : mPresetGroup));
		showPresetCards(CardSet.getCardSetMap().get(preset));
		boolean favorite = getFavorites().contains(preset.name());
		mFavoriteButton.setImageResource(favorite ? R.drawable.ic_star : R.drawable.ic_star_outline);
		mFavoriteButton.setContentDescription(getString(favorite ? R.string.favorite_remove : R.string.favorite_add));
		ImageViewCompat.setImageTintList(mFavoriteButton, ColorStateList.valueOf(getThemeColor(favorite ? R.attr.accentColor : R.attr.tableMutedTextColor)));
	}

	private int getThemeColor(int attr) {
		TypedValue value = new TypedValue();
		requireActivity().getTheme().resolveAttribute(attr, value, true);
		return value.data;
	}

	private Set<String> getFavorites() {
		return mPrefs.getStringSet(FAVORITES_PREF, Collections.<String>emptySet());
	}

	/** Makes the chosen preset a favourite or not. It stays chosen, in the favourites or in its expansion. */
	private void toggleFavorite() {
		GameType preset = getSelectedPreset();
		if (preset == null)
			return;
		Set<String> favorites = new HashSet<String>(getFavorites());
		if (!favorites.remove(preset.name()))
			favorites.add(preset.name());
		mPrefs.edit().putStringSet(FAVORITES_PREF, favorites).apply();
		showPresetGroups();
		String group = mPresetGroup;
		if (!mPresetGroups.contains(group) || !getPresetsOf(group).contains(preset))
			group = getMainGroup(preset);
		selectPresetGroup(group, preset);
	}

	/** What the expansion of the preset is about: the chosen one, or the newest one of a favourite */
	private void showExpansionText(Expansion expansion) {
		String text = ExpansionTexts.get(requireContext(), expansion);
		mPresetExpansionText.setText(text);
		mPresetExpansionName.setText(Strings.getExpansionName(expansion));
		mPresetExpansionName.setCompoundDrawables(ExpansionIcons.get(requireContext(), expansion, 16), null, null, null);
		TextViewCompat.setCompoundDrawableTintList(mPresetExpansionName, ColorStateList.valueOf(getThemeColor(R.attr.accentColor)));
	}

	private void showPresetCards(CardSet cardSet) {
		showPreviewCards(cardSet.getCards(), cardSet.getBaneCard(), Strings.getCardSetNotes(cardSet));
	}

	/** @param bane may be null */
	private void showPreviewCards(List<Card> all, Card bane, CharSequence notes) {
		ArrayList<MyCard> cards = new ArrayList<MyCard>();
		ArrayList<MyCard> extras = new ArrayList<MyCard>();
		for (Card c : all) {
			if (c.equals(Cards.potion))
				continue; // some presets list it, but it isn't a Kingdom card
			boolean isExtra = c.is(Type.Event) || c.is(Type.Project) || c.is(Type.Landmark) || c.is(Type.Way);
			(isExtra ? extras : cards).add(makePreviewCard(c, false));
		}
		if (bane != null)
			extras.add(makePreviewCard(bane, true));
		Collections.sort(cards, new MyCard.CardCostNameComparator());

		// In a custom game, each card shows where it comes from. The presets are listed by their expansions.
		mPresetCards.setShowsExpansions(mGameType == TypeOptions.RANDOM);
		mPresetExtras.setShowsExpansions(mGameType == TypeOptions.RANDOM);
		mPresetCards.clear();
		for (MyCard c : cards)
			mPresetCards.addCard(c);
		mPresetExtras.clear();
		for (MyCard c : extras)
			mPresetExtras.addCard(c);
		arrangeExtras();
		mGameCards.setText(notes);
		updateVisibility();
	}

	/** Events and the like are wider than high, as the real cards are, and in the middle below the others: two take up as much space as three of those */
	private void arrangeExtras() {
		GridView cards = (GridView) mPresetCardsGrid, extras = (GridView) mPresetExtrasGrid;
		int count = mPresetExtras.getCount();
		if (count == 0 || cards.getWidth() == 0)
			return;
		int columns = count <= 3 ? count : count == 4 ? 2 : 3;
		int gap = getResources().getDimensionPixelSize(R.dimen.margin_cards);
		int card = (cards.getWidth() - (cards.getNumColumns() - 1) * gap) / cards.getNumColumns();
		int width = (3 * card + gap) / 2;
		extras.setNumColumns(columns);
		ViewGroup.LayoutParams lp = extras.getLayoutParams();
		lp.width = columns * width + (columns - 1) * gap;
		extras.setLayoutParams(lp);
	}

	private static MyCard makePreviewCard(Card card, boolean isBane) {
		// The ID is the position in a running game. This one is never in use, so that the cost isn't taken from the last game.
		MyCard c = RemotePlayer.makeMyCard(card, Integer.MAX_VALUE, isBane, false, false, false, true);
		Strings.localizeMyCard(c);
		return c;
	}

	/** @return where the choice of an expansion is saved: the same place for all editions, so that it stays when the edition changes */
	private static String getUsePref(Expansion set) {
		return RANDOM_USE_SET_PREFIX + Editions.getFirst(set);
	}

	/** Until version 11.5b, each edition of Base and Intrigue had its own place */
	private boolean isChosenInOtherEdition(Expansion set) {
		return mPrefs.getBoolean(RANDOM_USE_SET_PREFIX + set, false);
	}

	private void initListeners() {
		mPlayersChoice.setOnCheckedChangeListener((group, id) -> updatePlayersVisibility());
		for (int i = 0; i < mPlayerNumbers.getChildCount(); i++) {
			((ToggleButton) mPlayerNumbers.getChildAt(i)).setOnCheckedChangeListener((button, checked) -> {
				if (getPlayerNumbers().isEmpty())
					button.setChecked(true); // one of them has to stay
			});
		}
		// Another choice draws the cards of a custom game again
		for (ToggleButton button : completeSets.values())
			button.setOnCheckedChangeListener((b, checked) -> refreshRandomPreview());
		for (RadioGroup choice : new RadioGroup[] { mSidewaysChoice, mPlatColonyChoice, mSheltersChoice })
			choice.setOnCheckedChangeListener((group, id) -> refreshRandomPreview());
	}

	private void selectExpansions(boolean selected) {
		mOptionsReady = false; // draws the cards only once
		for (ToggleButton button : completeSets.values())
			button.setChecked(selected);
		mOptionsReady = true;
		refreshRandomPreview();
	}

	/** Chooses the first, second or third button */
	private static void check(RadioGroup choice, int position) {
		choice.check(choice.getChildAt(position).getId());
	}

	private static int getChecked(RadioGroup choice) {
		return Math.max(0, choice.indexOfChild(choice.findViewById(choice.getCheckedRadioButtonId())));
	}

	/** @return whether the chosen expansions have enough cards for a game */
	private boolean hasEnoughCards() {
		int cards = 0;
		for (Map.Entry<Expansion, ToggleButton> set : completeSets.entrySet())
			cards += set.getValue().isChecked() ? set.getKey().getKingdomCards().size() : 0;
		return cards >= KINGDOM_SIZE;
	}

	/** @return whether the chosen expansions have Events, Projects, Landmarks or Ways */
	private boolean hasSidewaysCards() {
		for (Map.Entry<Expansion, ToggleButton> set : completeSets.entrySet()) {
			Expansion expansion = set.getKey();
			if (set.getValue().isChecked() && !(expansion.getEventCards().isEmpty() && expansion.getProjectCards().isEmpty()
					&& expansion.getLandmarkCards().isEmpty() && expansion.getWayCards().isEmpty()))
				return true;
		}
		return false;
	}

	/** Without enough cards, the title of the expansions asks for more, and the last cards stay, but can't be played. */
	private void showWhatIsPossible() {
		boolean possible = mGameType != TypeOptions.RANDOM || hasEnoughCards();
		mExpansionsTitle.setText(possible ? R.string.random_expansions : R.string.start_choose_expansion);
		for (View view : new View[] { mPresetCardsGrid, mPresetExtrasGrid, mGameCards })
			view.setAlpha(possible ? 1 : 0.35f);
		mPresetCardsGrid.setEnabled(possible);
		mPresetExtrasGrid.setEnabled(possible);
		mView.findViewById(R.id.butNewCards).setEnabled(possible);
		mStartGame.setEnabled(possible);

		boolean sideways = hasSidewaysCards();
		for (int i = 0; i < mSidewaysChoice.getChildCount(); i++)
			mSidewaysChoice.getChildAt(i).setEnabled(sideways);
		mSidewaysChoice.setAlpha(sideways ? 1 : 0.4f);
	}

	/** Auto, Yes or No, from the chance in percent that a game has these cards; -1 depends on the Kingdom cards */
	private static int chanceToPos(int percentChance) {
		return percentChance == 100 ? 1 : percentChance == 0 ? 2 : 0;
	}

	private static int posToChance(int pos) {
		return pos == 1 ? 100 : pos == 2 ? 0 : -1;
	}

	private void updateVisibility() {
		int randomVisibility = mGameType == TypeOptions.RANDOM ? View.VISIBLE : View.GONE;
		mRandomOptionsLayout.setVisibility(randomVisibility);
		mPresetChoice.setVisibility(mGameType == TypeOptions.PRESET ? View.VISIBLE : View.GONE);
		// The cards of a preset, of a custom game before it starts, or of a past game
		boolean random = mGameType == TypeOptions.RANDOM && mRandomKingdom != null;
		boolean given = mGameType == TypeOptions.SPECIFIED && !mGivenCards.isEmpty();
		int previewVisibility = mGameType == TypeOptions.PRESET || random || given ? View.VISIBLE : View.GONE;
		mPresetCardsGrid.setVisibility(previewVisibility);
		mPresetExtrasGrid.setVisibility(mPresetExtras.getCount() > 0 ? previewVisibility : View.GONE);
		mGameCards.setVisibility(mGameCards.length() > 0 ? previewVisibility : View.GONE);
		mPresetExpansion.setVisibility(mGameType == TypeOptions.PRESET && mPresetExpansionText.length() > 0 ? View.VISIBLE : View.GONE);
		mRandomPreviewButtons.setVisibility(random ? View.VISIBLE : View.GONE);
		showWhatIsPossible();
		refreshRandomPreview();
	}

	private void updatePlayersVisibility() {
		boolean random = hasRandomPlayers();
		mView.findViewById(R.id.chosenPlayers).setVisibility(random ? View.GONE : View.VISIBLE);
		mView.findViewById(R.id.randomPlayers).setVisibility(random ? View.VISIBLE : View.GONE);
	}

	private boolean hasRandomPlayers() {
		return getChecked(mPlayersChoice) == 1;
	}

	/** @return how many players a game with random ones can have */
	private List<Integer> getPlayerNumbers() {
		ArrayList<Integer> numbers = new ArrayList<Integer>();
		for (int i = 0; i < mPlayerNumbers.getChildCount(); i++) {
			if (((ToggleButton) mPlayerNumbers.getChildAt(i)).isChecked())
				numbers.add(MIN_PLAYERS + i);
		}
		return numbers;
	}

	/** @return the numbers of the last game. Those that had a chance in an older version still have one. */
	private String getPlayerNumbersPref() {
		String numbers = mPrefs.getString(RANDOM_PLAYER_NUMBERS, "");
		if (!numbers.isEmpty())
			return numbers;
		for (int i = MIN_PLAYERS; i <= MAX_PLAYERS; i++) {
			if (mPrefs.getInt(PROBABILITY_PLAYERS_PREFIX + (i == 2 ? "_2" : i <= 4 ? "_3_4" : "_5_6"), 1) > 0)
				numbers += (numbers.isEmpty() ? "" : ",") + i;
		}
		return numbers.isEmpty() ? "2,3,4" : numbers;
	}

	/**
	 * Adds the arguments of a custom game, as the choices on the page are.
	 * @param edit keeps the choices for the next time when it is committed
	 */
	private void addRandomArgs(ArrayList<String> strs, SharedPreferences.Editor edit) {
		StringBuilder type = new StringBuilder(GameType.Random.toString());
		boolean all = true;
		for (Map.Entry<Expansion, ToggleButton> set : completeSets.entrySet()) {
			boolean chosen = set.getValue().isChecked();
			if (chosen)
				type.append("-").append(set.getKey());
			all &= chosen;
			edit.putBoolean(getUsePref(set.getKey()), chosen);
		}
		edit.putBoolean(RANDOM_ALL_CARDS_PREF, all);
		strs.add(type.toString());

		// Events and the like only come from the chosen expansions
		int sideways = getChecked(mSidewaysChoice);
		edit.putInt(RANDOM_NUM_SIDEWAYS_CARDS_PREF, sideways);
		strs.add("-sidewayscardswithexpansion");
		if (sideways > 0 && hasSidewaysCards())
			strs.add("-eventcards" + sideways);

		int platColonyChance = posToChance(getChecked(mPlatColonyChoice));
		edit.putInt(PLAT_COLONY_PREF, platColonyChance);
		if (platColonyChance != -1)
			strs.add("-platcolony" + platColonyChance);
		int sheltersChance = posToChance(getChecked(mSheltersChoice));
		edit.putInt(SHELTERS_PREF, sheltersChance);
		if (sheltersChance != -1)
			strs.add("-useshelters" + sheltersChance);
	}

	/** Draws the cards of a custom game again when its choices have changed, and shows them. */
	private void refreshRandomPreview() {
		if (mGameType != TypeOptions.RANDOM || !mOptionsReady)
			return;
		showWhatIsPossible();
		if (!hasEnoughCards())
			return;
		ArrayList<String> args = new ArrayList<String>();
		addRandomArgs(args, mPrefs.edit()); // not committed
		if (args.equals(mRandomArgs))
			return;
		mRandomArgs = args;
		try {
			mRandomKingdom = new RandomKingdom(args);
		} catch (RuntimeException e) {
			Log.w("StartGameFragment", "can't draw the cards", e);
			mRandomKingdom = null; // the engine draws them when the game starts
		}
		showRandomPreview();
	}

	private void showRandomPreview() {
		if (mRandomKingdom != null)
			showPresetCards(mRandomKingdom.getCardSet());
	}

	/** The symbol of the expansion at the left of its button, in the colours of its text */
	private void showIcon(ToggleButton button, Expansion expansion) {
		Drawable icon = button == null ? null : ExpansionIcons.get(getActivity(), expansion, 18);
		if (icon == null)
			return;
		button.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
		TextViewCompat.setCompoundDrawableTintList(button, button.getTextColors());
	}

	private <T> ArrayAdapter<T> createArrayAdapter(ArrayList<T> list) {
		ArrayAdapter<T> adapter = new ArrayAdapter<T>(getActivity(), android.R.layout.simple_spinner_item, list);
		adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
		return adapter;
	}

	@Override
	public void onClick(View arg0) {
		if (!namesAreRight())
			return;
		SharedPreferences.Editor edit = mPrefs.edit();

		String[] cardsSpecified = null;
		String[] druidBoonsSpecified = null;
		ArrayList<String> strs = new ArrayList<String>();
		GameType g;

		switch (mGameType) {
		case RANDOM:
			edit.putString("gameType", TypeOptions.RANDOM.name());

			g = GameType.Random;
			addRandomArgs(strs, edit);
			if (mRandomKingdom != null) // the cards that were shown
				cardsSpecified = mRandomKingdom.getCardNames();
			break;
		case PRESET:
			edit.putString("gameType", TypeOptions.PRESET.name());
			g = ((GameTypeItem) mPresetSpinner.getSelectedItem()).getGameType();
			if (g != null)
				strs.add(g.toString());
			edit.putString("presetPref", g.toString());
			edit.putString("presetGroup", mPresetGroup);
			break;
		case SPECIFIED:
			cardsSpecified = mCardsPassOnStartup;
			druidBoonsSpecified = null;
			strs.add("Random");
			break;
		}

		List<Integer> numbers = getPlayerNumbers();
		edit.putBoolean(RANDOM_PLAYERS, hasRandomPlayers());
		edit.putString(RANDOM_PLAYER_NUMBERS, TextUtils.join(",", numbers));

		strs.add(HUMANPLAYER);
		if (hasRandomPlayers()) {
			int players = numbers.get(new Random().nextInt(numbers.size()));
			for (int i = 1; i < players; i++)
				strs.add(Player.RANDOM_AI);
		} else {
			strs.addAll(mSeats.getPlayers());
			strs.add(Game.SEAT_ORDER_ARG);
		}

		strs.addAll(GameOptions.get(getActivity()));

		if (cardsSpecified != null) {
			StringBuilder sb = new StringBuilder();
			sb.append("-cards=");
			boolean first = true;
			for (String card : cardsSpecified) {
				if (first)
					first = false;
				else
					sb.append("-");
				sb.append(card);
			}
			if (druidBoonsSpecified != null) {
				for (String card : druidBoonsSpecified) {
					sb.append("-");
					sb.append(card);
				}
			}
			Log.d("Cards specified", sb.toString());
			strs.add(sb.toString());
		}
		edit.commit();

		try {
			((OnStartGameListener) getActivity()).onStartGameClick(strs);
		} catch (ClassCastException e) {
			throw new ClassCastException(getActivity().toString() + " must implement OnStartGameListener");
		}
	}

	@Override
	public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
		if (parent.getItemAtPosition(pos) == getResources().getString(R.string.game_type_random)) {
			mGameType = TypeOptions.RANDOM;
		} else if (parent.getItemAtPosition(pos) == getResources().getString(R.string.game_type_preset)) {
			mGameType = TypeOptions.PRESET;
		} else if (parent.getItemAtPosition(pos).equals(mGivenCardsName)) {
			mGameType = TypeOptions.SPECIFIED;
		}
		// The same grids show the cards of a preset or of a custom game
		if (mGameType == TypeOptions.PRESET)
			showPreset();
		else if (mGameType == TypeOptions.RANDOM)
			showRandomPreview();
		else if (mGameType == TypeOptions.SPECIFIED)
			showPreviewCards(mGivenCards, null, "");
		updateVisibility();
	}

	@Override
	public void onNothingSelected(AdapterView<?> parent) {
		// Nothing selected - so let's do nothing
	}

	// Container Activity must implement this interface
	public interface OnStartGameListener {
		public void onStartGameClick(ArrayList<String> values);

		/** @return false if there is no place for the title, then the page shows it */
		public boolean showPageTitle(int titleId);
	}

}
