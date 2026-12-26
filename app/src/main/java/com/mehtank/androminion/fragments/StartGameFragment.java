package com.mehtank.androminion.fragments;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Collections;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.content.res.Resources;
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
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.CompoundButton.OnCheckedChangeListener;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Toast;
import android.widget.TextView;
import android.widget.ToggleButton;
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
import com.mehtank.androminion.ui.PlayerSpinner;
import com.mehtank.androminion.activities.GameActivity;
import com.mehtank.androminion.ui.Strings;
import com.mehtank.androminion.ui.CardView;
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.GameOptions;
import com.vdom.api.GameType;
import com.vdom.core.CardSet;
import com.vdom.core.Cards;
import com.vdom.core.Expansion;
import com.vdom.core.CardSet.ExpansionAllocation;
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
	private static final String RANDOM_DEFAULT_NON_KINGDOM_CARDS_PREF = "randomDefaultNonKingdomCards";
	private static final String RANDOM_COMBINE_SIDEWAYS_CARDS_PREF = "randomCombineSidewaysCards";
	private static final int MAX_NUM_MAX_SIDEWAYS_CARDS = 5;
	private static final String RANDOM_NUM_SIDEWAYS_CARDS_PREF = "randomNumSidewaysCards";
	private static final String RANDOM_NUM_EVENTS_PREF = "randomNumberEvents";
	private static final String RANDOM_NUM_PROJECTS_PREF = "randomNumberProjects";
	private static final String RANDOM_NUM_LANDMARKS_PREF = "randomNumberLandmarks";
	private static final String RANDOM_NUM_WAYS_PREF = "randomNumberWays";
	private static final String RANDOM_USE_SET_PREFIX = "randomUse";
	private static final String RANDOM_LIMIT_EXPANSIONS_PREF = "randomLimitExpansions";
	private static final String RANDOM_EXPANSION_ALLOCATION_PREF = "randomExpansionAllocation";
	private static final String RANDOM_SIDEWAYS_CARDS_WITH_EXPANSION_PREF = "randomSidewaysCardsWithExpansion";
	private static final String RANDOM_PLAYERS = "randomPlayers";
	private static final String PROBABILITY_PLAYERS_PREFIX = "probabilityPlayers";
	private static final int DEFAULT_MAX_RANDOM_SIDEWAYS = 2;
	private static final int DEFAULT_MAX_RANDOM_EVENTS = 1;
	private static final int DEFAULT_MAX_RANDOM_PROJECTS = 1;
	private static final int DEFAULT_MAX_RANDOM_LANDMARKS = 1;
	private static final int DEFAULT_MAX_RANDOM_WAYS = 1;
	private static final int MAX_PLAYERS_PROBABILITY_SEEKBAR = 10;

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
	/** The groups in the first list: FAVORITES or the name of an expansion */
	private final ArrayList<String> mPresetGroups = new ArrayList<String>();
	private ArrayAdapter<String> mPresetGroupAdapter;
	private ArrayAdapter<GameTypeItem> mPresetAdapter;
	private String mPresetGroup;
	LinearLayout mRandomOptionsLayout;
	CheckBox mRandomAllCheckbox;
	CheckBox mNonKingdomDefaultCheckbox;
	LinearLayout mNonKingdomCardOptionsLayout;
	CheckBox mCombineMaxSidewaysCardsCheckbox;
	TextView mGameCards;
	/** What the expansion of the preset is about, with its name above it */
	private View mPresetExpansion;
	private TextView mPresetExpansionName, mPresetExpansionText;
	/** The cards of a random game, shown before it starts, or null */
	private RandomKingdom mRandomKingdom;
	/** The arguments mRandomKingdom was drawn with */
	private ArrayList<String> mRandomArgs;
	/** False while the page is built: the options of a random game aren't all there yet */
	private boolean mOptionsReady;
	private View mRandomPreviewButtons;
	LinearLayout mPlatColonyLayout;
	Spinner mPlatColonySpinner;
	LinearLayout mSheltersLayout;
	Spinner mSheltersSpinner;
	LinearLayout mSidewaysCardsAmountLayout;
	LinearLayout mSidewaysCardsAmountsLayout;
	Spinner mRandomSidewaysCardsSpinner;
	Spinner mRandomEventsSpinner;
	Spinner mRandomProjectsSpinner;
	Spinner mRandomLandmarksSpinner;
	Spinner mRandomWaysSpinner;
	CheckBox mKeepSidewaysCardsWithExpansionCheckbox;
	LinearLayout mSelectExpansionLayout;
	ToggleButton mRandomBase;
	ToggleButton mRandomIntrigue;
	ToggleButton mRandomSeaside;
	ToggleButton mRandomAlchemy;
	ToggleButton mRandomProsperity;
	ToggleButton mRandomCornucopia;
	ToggleButton mRandomHinterlands;
	ToggleButton mRandomDarkAges;
	ToggleButton mRandomGuilds;
	ToggleButton mRandomAdventures;
	ToggleButton mRandomEmpires;
	ToggleButton mRandomNocturne;
	ToggleButton mRandomRenaissance;
	ToggleButton mRandomMenagerie;
	Map<Expansion, ToggleButton> completeSets;
	ToggleButton mRandomPromo;
	Spinner mRandomLimitExpansionsSpinner;
	Spinner mRandomExpansionsAllocationSpinner;
	CheckBox mRandomPlayersCheckbox;
	LinearLayout mRandomPlayersLayout;
	SeekBar mProbability_2_players;
	SeekBar mProbability_3_4_players;
	SeekBar mProbability_5_6_players;
	List<LinearLayout> mPlayersLayout;
	Spinner mPlayer2;
	Spinner mPlayer3;
	Spinner mPlayer4;
	Spinner mPlayer5;
	Spinner mPlayer6;
	/** Players 2 to 6, and the names of the people among them */
	Spinner[] mPlayerSpinners;
	EditText[] mPlayerNames;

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
	String[] mCardsPassOnStartup;

	// TODO: find a better solution for these
	public static final String HUMANPLAYER = "Human Player";
	/**
	 * How strong the computer players are, 1 to 5 stars: from a round robin of 2517 two-player games among all ten, both
	 * seating orders, random Kingdoms from all sets with Events and the like (2026-12-22). Win rates: Vera 63%,
	 * Otto 61%, Bill 61%, Drew 57%, Sarah 55%, Earl 53%, Patrick 45%, Gus 42%, Chuck 32%, Mary 29%.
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
		STRENGTH.put("Chuck (AI)", 1);
		STRENGTH.put("Mary (AI)", 1);
		STYLE.put("Sarah (AI)", R.string.ai_style_sarah);
		STYLE.put("Drew (AI)", R.string.ai_style_drew);
		STYLE.put("Earl (AI)", R.string.ai_style_earl);
		STYLE.put("Patrick (AI)", R.string.ai_style_patrick);
		STYLE.put("Mary (AI)", R.string.ai_style_mary);
		STYLE.put("Chuck (AI)", R.string.ai_style_chuck);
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

	public static final String[] PLAYERTYPES = { "Drew (AI)", "Earl (AI)", "Mary (AI)", "Chuck (AI)", "Sarah (AI)", "Patrick (AI)",
			"Bill (AI)", "Vera (AI)", "Otto (AI)", "Gus (AI)", Player.RANDOM_AI, };

	/** The computer players in the players' picker, the hardest first: by stars, then by the win rates above */
	private static final String[] BY_STRENGTH = { "Vera (AI)", "Otto (AI)", "Bill (AI)", "Drew (AI)", "Sarah (AI)",
			"Earl (AI)", "Patrick (AI)", "Gus (AI)", "Chuck (AI)", "Mary (AI)" };

	/** @return how a player's choice is shown, e.g. "Earl ★★★☆☆" or "Person (local)" */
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

	/** The choices of a player: the computer players in two columns, then the people, then nobody */
	private void showPlayerPicker(PlayerSpinner spinner) {
		ArrayList<String> computers = new ArrayList<String>(Arrays.asList(BY_STRENGTH));
		computers.add(Player.RANDOM_AI);
		PlayerPickerDialog.show(getActivity(), spinner, new PlayerPickerDialog.Choices() {
			@Override
			public String label(String item) {
				return playerLabel(item);
			}

			@Override
			public String description(String item) {
				return playerDescription(item);
			}
		}, computers, Arrays.asList(HUMANPLAYER, NetPlay.NETWORK_PLAYER), getString(R.string.none_game_start));
	}

	/** Seats of other people on this device are HUMANPLAYER, this and their name */
	public static final String PERSON_PREFIX = HUMANPLAYER + ":";
	private static final int MAX_NAME_LENGTH = 16;

	enum TypeOptions {
		RANDOM, PRESET, /** no longer offered, but it can be in the settings of an older version */ LAST, SPECIFIED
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

		mNonKingdomDefaultCheckbox = (CheckBox) mView.findViewById(R.id.checkboxNonKingdomDefault);
		mNonKingdomCardOptionsLayout = (LinearLayout) mView.findViewById(R.id.linearLayoutNonKingdomCardOptions);
		mPlatColonyLayout = (LinearLayout) mView.findViewById(R.id.linearLayoutPlatinumColony);
		mPlatColonySpinner = (Spinner) mView.findViewById(R.id.spinnerPlatinumColony);
		mSheltersLayout = (LinearLayout) mView.findViewById(R.id.linearLayoutShelters);
		mSheltersSpinner = (Spinner) mView.findViewById(R.id.spinnerShelters);
		mCombineMaxSidewaysCardsCheckbox = (CheckBox) mView.findViewById(R.id.checkboxCombineMaxSidewaysCards);
		mSidewaysCardsAmountLayout = (LinearLayout) mView.findViewById(R.id.linearLayoutSidewaysCardsAmount);
		mSidewaysCardsAmountsLayout = (LinearLayout) mView.findViewById(R.id.linearLayoutSidewaysCardsAmounts);
		mRandomSidewaysCardsSpinner = (Spinner) mView.findViewById(R.id.spinnerRandomSidewaysCards);
		mRandomEventsSpinner = (Spinner) mView.findViewById(R.id.spinnerRandomEvents);
		mRandomProjectsSpinner = (Spinner) mView.findViewById(R.id.spinnerRandomProjects);
		mRandomLandmarksSpinner = (Spinner) mView.findViewById(R.id.spinnerRandomLandmarks);
		mRandomWaysSpinner = (Spinner) mView.findViewById(R.id.spinnerRandomWays);
		mKeepSidewaysCardsWithExpansionCheckbox = (CheckBox) mView.findViewById(R.id.checkboxKeepSidewaysCardsWithExpansion);
		mKeepSidewaysCardsWithExpansionCheckbox.setOnClickListener(v -> refreshRandomPreview());

		mRandomAllCheckbox = (CheckBox) mView.findViewById(R.id.checkboxRandomAll);
		mSelectExpansionLayout = (LinearLayout) mView.findViewById(R.id.linearLayoutSelectExpansion);
		
		mRandomLimitExpansionsSpinner = (Spinner) mView.findViewById(R.id.spinnerRandomLimitExpansions);
		mRandomExpansionsAllocationSpinner = (Spinner) mView.findViewById(R.id.spinnerRandomExpansionsAllocation);
		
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

		mRandomPlayersCheckbox = (CheckBox) mView.findViewById(R.id.checkboxRandomPlayers);
		mRandomPlayersLayout = (LinearLayout) mView.findViewById(R.id.linearLayoutRandomPlayers);
		mProbability_2_players = (SeekBar) mView.findViewById(R.id.seekBar_2_Players);
		mProbability_3_4_players = (SeekBar) mView.findViewById(R.id.seekBar_3_4_Players);
		mProbability_5_6_players = (SeekBar) mView.findViewById(R.id.seekBar_5_6_Players);
		mPlayersLayout = new ArrayList<LinearLayout>();
		mPlayersLayout.add((LinearLayout) mView.findViewById(R.id.linearLayoutPlayer1));
		mPlayersLayout.add((LinearLayout) mView.findViewById(R.id.linearLayoutPlayer2));
		mPlayersLayout.add((LinearLayout) mView.findViewById(R.id.linearLayoutPlayer3));
		mPlayersLayout.add((LinearLayout) mView.findViewById(R.id.linearLayoutPlayer4));
		mPlayersLayout.add((LinearLayout) mView.findViewById(R.id.linearLayoutPlayer5));
		mPlayersLayout.add((LinearLayout) mView.findViewById(R.id.linearLayoutPlayer6));

		// Init prefs
		mPrefs = PreferenceManager.getDefaultSharedPreferences(getActivity());

		completeSets = new HashMap<Expansion, ToggleButton>();
		completeSets.put(getBaseEdition(), mRandomBase = (ToggleButton) mView.findViewById(R.id.toggleButtonBaseSet));
		completeSets.put(getIntrigueEdition(), mRandomIntrigue = (ToggleButton) mView.findViewById(R.id.toggleButtonIntrigue));
		completeSets.put(Expansion.Seaside, mRandomSeaside = (ToggleButton) mView.findViewById(R.id.toggleButtonSeaside));
		completeSets.put(Expansion.Alchemy, mRandomAlchemy = (ToggleButton) mView.findViewById(R.id.toggleButtonAlchemy));
		completeSets.put(Expansion.Prosperity, mRandomProsperity = (ToggleButton) mView.findViewById(R.id.toggleButtonProsperity));
		completeSets.put(Expansion.Cornucopia, mRandomCornucopia = (ToggleButton) mView.findViewById(R.id.toggleButtonCornucopia));
		completeSets.put(Expansion.Hinterlands, mRandomHinterlands = (ToggleButton) mView.findViewById(R.id.toggleButtonHinterlands));
		completeSets.put(Expansion.DarkAges, mRandomDarkAges = (ToggleButton) mView.findViewById(R.id.toggleButtonDarkAges));
		completeSets.put(Expansion.Guilds, mRandomGuilds = (ToggleButton) mView.findViewById(R.id.toggleButtonGuilds));
		completeSets.put(Expansion.Adventures, mRandomAdventures = (ToggleButton) mView.findViewById(R.id.toggleButtonAdventures));
		completeSets.put(Expansion.Empires, mRandomEmpires = (ToggleButton) mView.findViewById(R.id.toggleButtonEmpires));
		completeSets.put(Expansion.Nocturne, mRandomNocturne = (ToggleButton) mView.findViewById(R.id.toggleButtonNocturne));
		completeSets.put(Expansion.Renaissance, mRandomRenaissance = (ToggleButton) mView.findViewById(R.id.toggleButtonRenaissance));
		completeSets.put(Expansion.Menagerie, mRandomMenagerie = (ToggleButton) mView.findViewById(R.id.toggleButtonMenagerie));
		mRandomPromo = (ToggleButton) mView.findViewById(R.id.toggleButtonPromo);
		for (Map.Entry<Expansion, ToggleButton> set : completeSets.entrySet())
			showIcon(set.getValue(), set.getKey());
		showIcon(mRandomPromo, Expansion.Promo);

		mPlayer2 = (Spinner) mView.findViewById(R.id.spPlayer2);
		mPlayer3 = (Spinner) mView.findViewById(R.id.spPlayer3);
		mPlayer4 = (Spinner) mView.findViewById(R.id.spPlayer4);
		mPlayer5 = (Spinner) mView.findViewById(R.id.spPlayer5);
		mPlayer6 = (Spinner) mView.findViewById(R.id.spPlayer6);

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
				showPage(false);
			}
		};
		requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), mBackToGameType);

		mPresetCards = newCardGrid(R.id.presetCards, CardView.getSmallPileLayout(getActivity(), false));
		mPresetCardsGrid = mView.findViewById(R.id.presetCards);
		mPresetExtras = newCardGrid(R.id.presetExtras, CardView.getSmallPileLayout(getActivity(), true));
		mPresetExtrasGrid = mView.findViewById(R.id.presetExtras);

		mBasis = getBasis();

		// Fill cardset spinner with values
		ArrayList<String> cardspinnerlist = new ArrayList<String>();
		cardspinnerlist.add(getResources().getString(R.string.game_type_random));
		cardspinnerlist.add(getResources().getString(R.string.game_type_preset));
		if (getArguments() != null && getArguments().containsKey("cards")) {
			cardspinnerlist.add(getResources().getString(R.string.game_type_specified));
			mCardsPassOnStartup = getArguments().getStringArray("cards");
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
			mCardsetSpinner.setSelection(cardspinnerlist.indexOf(getResources().getString(R.string.game_type_specified)));
			break;
		}

		// Fill card set spinners
		ArrayList<Expansion> blackListedExpansions = new ArrayList<Expansion>();
		switch (getBaseEdition()) {
		case Base:
			blackListedExpansions.add(Expansion.Base2E);
			break;
		case Base2E:
			blackListedExpansions.add(Expansion.Base);
			break;
		default:
			break;
		}
		switch (getIntrigueEdition()) {
		case Intrigue:
			blackListedExpansions.add(Expansion.Intrigue2E);
			break;
		case Intrigue2E:
			blackListedExpansions.add(Expansion.Intrigue);
			break;
		default:
			break;
		}

		setUpPresets(blackListedExpansions);

		// Fill platinum/colony & shelters spinners
		int platColonyChance = mPrefs.getInt(PLAT_COLONY_PREF, -1);
		ArrayList<String> platColonySpinnerList = new ArrayList<String>();
		platColonySpinnerList.add(getResources().getString(R.string.include_cards_random));
		platColonySpinnerList.add(getResources().getString(R.string.include_cards_yes));
		platColonySpinnerList.add(getResources().getString(R.string.include_cards_no));
		platColonySpinnerList.add(String.format(getResources().getString(R.string.include_cards_percent), 25));
		platColonySpinnerList.add(String.format(getResources().getString(R.string.include_cards_percent), 50));
		platColonySpinnerList.add(String.format(getResources().getString(R.string.include_cards_percent), 75));
		ArrayAdapter<String> platColonyAdapter = createArrayAdapter(platColonySpinnerList);
		mPlatColonySpinner.setAdapter(platColonyAdapter);
		mPlatColonySpinner.setSelection(chanceToPos(platColonyChance));

		int sheltersChance = mPrefs.getInt(SHELTERS_PREF, -1);
		ArrayList<String> sheltersSpinnerList = new ArrayList<String>();
		sheltersSpinnerList.add(getResources().getString(R.string.include_cards_random));
		sheltersSpinnerList.add(getResources().getString(R.string.include_cards_yes));
		sheltersSpinnerList.add(getResources().getString(R.string.include_cards_no));
		sheltersSpinnerList.add(String.format(getResources().getString(R.string.include_cards_percent), 25));
		sheltersSpinnerList.add(String.format(getResources().getString(R.string.include_cards_percent), 50));
		sheltersSpinnerList.add(String.format(getResources().getString(R.string.include_cards_percent), 75));
		ArrayAdapter<String> sheltersAdapter = createArrayAdapter(sheltersSpinnerList);
		mSheltersSpinner.setAdapter(sheltersAdapter);
		mSheltersSpinner.setSelection(chanceToPos(sheltersChance));

		// Fill random game options
		mRandomAllCheckbox.setChecked(mPrefs.getBoolean(RANDOM_ALL_CARDS_PREF, true));
		mNonKingdomDefaultCheckbox.setChecked(mPrefs.getBoolean(RANDOM_DEFAULT_NON_KINGDOM_CARDS_PREF, true));
		mCombineMaxSidewaysCardsCheckbox.setChecked(mPrefs.getBoolean(RANDOM_COMBINE_SIDEWAYS_CARDS_PREF, true));
		
		int numEvents = mPrefs.getInt(RANDOM_NUM_EVENTS_PREF, -DEFAULT_MAX_RANDOM_EVENTS);
		int totalEvents = Cards.eventsCards.size();
		numEvents = Math.min(totalEvents, numEvents);
		numEvents = Math.max(numEvents, -MAX_NUM_MAX_SIDEWAYS_CARDS);
		ArrayList<String> eventsSpinnerList = new ArrayList<String>();
		for (int i = MAX_NUM_MAX_SIDEWAYS_CARDS; i > 0; --i) {
			eventsSpinnerList.add(String.format(getResources().getString(R.string.random_sideways_max_x), i));
		}
		eventsSpinnerList.add(getResources().getString(R.string.random_events_none));
		for (int i = 0; i < totalEvents; ++i) {
			eventsSpinnerList.add((i + 1) + "");
		}
		ArrayAdapter<String> numEventsAdapter = createArrayAdapter(eventsSpinnerList);
		mRandomEventsSpinner.setAdapter(numEventsAdapter);
		mRandomEventsSpinner.setSelection(numSidewaysToPos(numEvents));
		
		int numProjects = mPrefs.getInt(RANDOM_NUM_PROJECTS_PREF, -DEFAULT_MAX_RANDOM_PROJECTS);
		int totalProjects = Cards.projectCards.size();
		numProjects = Math.min(totalProjects, numProjects);
		numProjects = Math.max(numProjects, -MAX_NUM_MAX_SIDEWAYS_CARDS);
		ArrayList<String> projectsSpinnerList = new ArrayList<String>();
		for (int i = MAX_NUM_MAX_SIDEWAYS_CARDS; i > 0; --i) {
			projectsSpinnerList.add(String.format(getResources().getString(R.string.random_sideways_max_x), i));
		}
		projectsSpinnerList.add(getResources().getString(R.string.random_projects_none));
		for (int i = 0; i < totalProjects; ++i) {
			projectsSpinnerList.add((i + 1) + "");
		}
		ArrayAdapter<String> numProjectsAdapter = createArrayAdapter(projectsSpinnerList);
		mRandomProjectsSpinner.setAdapter(numProjectsAdapter);
		mRandomProjectsSpinner.setSelection(numSidewaysToPos(numProjects));

		int numLandmarks = mPrefs.getInt(RANDOM_NUM_LANDMARKS_PREF, -DEFAULT_MAX_RANDOM_LANDMARKS);
		int totalLandmarks = Cards.landmarkCards.size();
		numLandmarks = Math.min(totalLandmarks, numLandmarks);
		numLandmarks = Math.max(numLandmarks, -MAX_NUM_MAX_SIDEWAYS_CARDS);
		ArrayList<String> landmarksSpinnerList = new ArrayList<String>();
		for (int i = MAX_NUM_MAX_SIDEWAYS_CARDS; i > 0; --i) {
			landmarksSpinnerList.add(String.format(getResources().getString(R.string.random_sideways_max_x), i));
		}
		landmarksSpinnerList.add(getResources().getString(R.string.random_landmarks_none));
		for (int i = 0; i < totalLandmarks; ++i) {
			landmarksSpinnerList.add((i + 1) + "");
		}
		ArrayAdapter<String> numLandmarksAdapter = createArrayAdapter(landmarksSpinnerList);
		mRandomLandmarksSpinner.setAdapter(numLandmarksAdapter);
		mRandomLandmarksSpinner.setSelection(numSidewaysToPos(numLandmarks));
		
		int numWays = mPrefs.getInt(RANDOM_NUM_WAYS_PREF, -DEFAULT_MAX_RANDOM_WAYS);
		int totalWays = Cards.wayCards.size();
		numWays = Math.min(totalWays, numWays);
		numWays = Math.max(numWays, -MAX_NUM_MAX_SIDEWAYS_CARDS);
		ArrayList<String> waysSpinnerList = new ArrayList<String>();
		for (int i = MAX_NUM_MAX_SIDEWAYS_CARDS; i > 0; --i) {
			waysSpinnerList.add(String.format(getResources().getString(R.string.random_sideways_max_x), i));
		}
		waysSpinnerList.add(getResources().getString(R.string.random_ways_none));
		for (int i = 0; i < totalWays; ++i) {
			waysSpinnerList.add((i + 1) + "");
		}
		ArrayAdapter<String> numWaysAdapter = createArrayAdapter(waysSpinnerList);
		mRandomWaysSpinner.setAdapter(numWaysAdapter);
		mRandomWaysSpinner.setSelection(numSidewaysToPos(numWays));

		int numSideways = mPrefs.getInt(RANDOM_NUM_SIDEWAYS_CARDS_PREF, -DEFAULT_MAX_RANDOM_SIDEWAYS);
		int totalSideways = totalEvents + totalProjects + totalLandmarks + totalWays;
		numSideways = Math.min(totalSideways, numSideways);
		numSideways = Math.max(numSideways, -MAX_NUM_MAX_SIDEWAYS_CARDS);
		ArrayList<String> sidewaysSpinnerList = new ArrayList<String>();
		for (int i = MAX_NUM_MAX_SIDEWAYS_CARDS; i > 0; --i) {
			sidewaysSpinnerList.add(String.format(getResources().getString(R.string.random_sideways_max_x), i));
		}
		sidewaysSpinnerList.add(getResources().getString(R.string.random_sideways_none));
		for (int i = 0; i < totalSideways; ++i) {
			sidewaysSpinnerList.add((i + 1) + "");
		}
		ArrayAdapter<String> numSidewaysAdapter = createArrayAdapter(sidewaysSpinnerList);
		mRandomSidewaysCardsSpinner.setAdapter(numSidewaysAdapter);
		mRandomSidewaysCardsSpinner.setSelection(numSidewaysToPos(numSideways));
		
		mKeepSidewaysCardsWithExpansionCheckbox.setChecked(mPrefs.getBoolean(RANDOM_SIDEWAYS_CARDS_WITH_EXPANSION_PREF, false));
		
		for (Expansion set : completeSets.keySet()) {
			completeSets.get(set).setChecked(mPrefs.getBoolean(RANDOM_USE_SET_PREFIX + set, set == Expansion.Base));
		}
		mRandomPromo.setChecked(mPrefs.getBoolean(RANDOM_USE_SET_PREFIX + Expansion.Promo, false));

		// ensure we always have enough cards selected to make a valid Kingdom
		int numChecked = getNumChecked();
		if (numChecked == 0) {
			mRandomBase.setChecked(true);
			mRandomBase.setEnabled(false);
		} else if (numChecked == 1) {
			disableFirstSelected();
		}
		
		// Expansion selection option
		
		int limitExpansions = mPrefs.getInt(RANDOM_LIMIT_EXPANSIONS_PREF, 0);
		ArrayList<String> limitExpansionsSpinnerList = new ArrayList<String>();
		limitExpansionsSpinnerList.add(getResources().getString(R.string.random_expansions_select_all));
		int numExpansions = Expansion.values().length - 4; // 4 is number of full second edition variants
		for (int i = 1; i <= numExpansions; ++i) {
			limitExpansionsSpinnerList.add(String.format(getResources().getString(R.string.random_expansions_select_x), i));
		}
		ArrayAdapter<String> limitExpansionsAdapter = createArrayAdapter(limitExpansionsSpinnerList);
		mRandomLimitExpansionsSpinner.setAdapter(limitExpansionsAdapter);
		mRandomLimitExpansionsSpinner.setSelection(limitExpansions);
		
		ExpansionAllocation expansionAllocation = 
				ExpansionAllocation.valueOf(mPrefs.getString(RANDOM_EXPANSION_ALLOCATION_PREF, ExpansionAllocation.Random.name()));
		ArrayList<String> expansionAllocationSpinnerList = new ArrayList<String>();
		for (ExpansionAllocation ea : ExpansionAllocation.values()) {
			Resources r = getActivity().getResources();
            int id = r.getIdentifier("random_expansion_allocation_" + ea.toString().toLowerCase(Locale.ENGLISH), "string", getActivity().getPackageName());
			expansionAllocationSpinnerList.add(getResources().getString(id));
		}
		ArrayAdapter<String> expansionAllocationAdapter = createArrayAdapter(expansionAllocationSpinnerList);
		mRandomExpansionsAllocationSpinner.setAdapter(expansionAllocationAdapter);
		mRandomExpansionsAllocationSpinner.setSelection(allocationToPos(expansionAllocation));
		
		mRandomPlayersCheckbox.setChecked(mPrefs.getBoolean(RANDOM_PLAYERS, false));
		mProbability_2_players.setMax(MAX_PLAYERS_PROBABILITY_SEEKBAR);
		mProbability_3_4_players.setMax(MAX_PLAYERS_PROBABILITY_SEEKBAR);
		mProbability_5_6_players.setMax(MAX_PLAYERS_PROBABILITY_SEEKBAR);
		mProbability_2_players.setProgress(mPrefs.getInt(PROBABILITY_PLAYERS_PREFIX + "_2", MAX_PLAYERS_PROBABILITY_SEEKBAR));
		mProbability_3_4_players.setProgress(mPrefs.getInt(PROBABILITY_PLAYERS_PREFIX + "_3_4", MAX_PLAYERS_PROBABILITY_SEEKBAR));
		mProbability_5_6_players.setProgress(mPrefs.getInt(PROBABILITY_PLAYERS_PREFIX + "_5_6", MAX_PLAYERS_PROBABILITY_SEEKBAR));
		
		initListeners();

		// Fill player spinners
		String player = getString(R.string.player);
		((TextView) mView.findViewById(R.id.txtPlayer1)).setText(player + " 1");

		// The choices open in a picker of their own, see showPlayerPicker(); the field shows the chosen one
		ArrayList<String> players = new ArrayList<String>(Arrays.asList(PLAYERTYPES));
		players.add(HUMANPLAYER);
		players.add(NetPlay.NETWORK_PLAYER);
		players.add(getString(R.string.none_game_start));
		ArrayAdapter<String> adapter = new ArrayAdapter<String>(getActivity(), android.R.layout.simple_spinner_item, players) {
			@Override
			public View getView(int position, View convertView, ViewGroup parent) {
				// Two lines for a computer player: the name with the stars, and how it plays
				View view = convertView != null && convertView.getId() == R.id.playerChoice ? convertView
						: LayoutInflater.from(parent.getContext()).inflate(R.layout.view_player_choice, parent, false);
				String item = getItem(position);
				((TextView) view.findViewById(R.id.playerName)).setText(playerLabel(item));
				TextView style = (TextView) view.findViewById(R.id.playerStyle);
				String description = playerDescription(item);
				style.setText(description);
				style.setVisibility(description != null ? View.VISIBLE : View.GONE);
				return view;
			}

			@Override
			public View getDropDownView(int position, View convertView, ViewGroup parent) {
				TextView view = (TextView) super.getDropDownView(position, convertView, parent);
				view.setText(playerLabel(getItem(position)));
				return view;
			}
		};
		adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);

		((TextView) mView.findViewById(R.id.txtPlayer2)).setText(player + " 2");
		mPlayer2.setPrompt(player + " 2");
		mPlayer2.setAdapter(adapter);
		selectPlayer(mPlayer2, adapter, "gamePref2");

		((TextView) mView.findViewById(R.id.txtPlayer3)).setText(player + " 3");
		mPlayer3.setPrompt(player + " 3");
		mPlayer3.setAdapter(adapter);
		selectPlayer(mPlayer3, adapter, "gamePref3");

		((TextView) mView.findViewById(R.id.txtPlayer4)).setText(player + " 4");
		mPlayer4.setPrompt(player + " 4");
		mPlayer4.setAdapter(adapter);
		selectPlayer(mPlayer4, adapter, "gamePref4");

		((TextView) mView.findViewById(R.id.txtPlayer5)).setText(player + " 5");
		mPlayer5.setPrompt(player + " 5");
		mPlayer5.setAdapter(adapter);
		selectPlayer(mPlayer5, adapter, "gamePref5");

		((TextView) mView.findViewById(R.id.txtPlayer6)).setText(player + " 6");
		mPlayer6.setPrompt(player + " 6");
		mPlayer6.setAdapter(adapter);
		selectPlayer(mPlayer6, adapter, "gamePref6");

		mPlayerSpinners = new Spinner[] { mPlayer2, mPlayer3, mPlayer4, mPlayer5, mPlayer6 };
		mPlayerNames = new EditText[mPlayerSpinners.length];
		for (int i = 0; i < mPlayerSpinners.length; i++) {
			mPlayerNames[i] = newNameField(mPlayersLayout.get(i + 1), i + 2);
			((PlayerSpinner) mPlayerSpinners[i]).setPicker(this::showPlayerPicker);
			mPlayerSpinners[i].setOnItemSelectedListener(new OnItemSelectedListener() {
				@Override
				public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
					updatePeople();
				}

				@Override
				public void onNothingSelected(AdapterView<?> parent) {
				}
			});
		}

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
		StringBuilder basis = new StringBuilder().append(getBaseEdition()).append(getIntrigueEdition());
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
		if (!checkNames())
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
				.show();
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
		grid.setOnItemClickListener(new OnItemClickListener() {
			@Override
			public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
				if (mGameType == TypeOptions.RANDOM && mRandomKingdom != null) {
					// A random game: the card is swapped for another one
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
	private void setUpPresets(List<Expansion> blackListedExpansions) {
		mPresets.clear();
		TypeLoop: for (GameType type : GameType.values()) {
			if (type == GameType.Specified || type.name().startsWith("Random") || type.getExpansions().isEmpty())
				continue;
			for (Expansion expansion : type.getExpansions()) {
				if (blackListedExpansions.contains(expansion))
					continue TypeLoop;
			}
			mPresets.add(type);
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

		String defaultGameType = getBaseEdition().equals(Expansion.Base) ? "FirstGame" : "FirstGame2";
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
			if (type.getExpansions().contains(expansion))
				(type.getExpansions().size() == 1 ? alone : mixed).add(type);
		}
		Collections.sort(mixed, (a, b) -> getFirstOtherExpansion(a, expansion) - getFirstOtherExpansion(b, expansion));
		alone.addAll(mixed);
		return alone;
	}

	private static int getFirstOtherExpansion(GameType type, Expansion expansion) {
		int first = Integer.MAX_VALUE;
		for (Expansion other : type.getExpansions()) {
			if (other != expansion)
				first = Math.min(first, other.ordinal());
		}
		return first;
	}

	/** @return the group of a preset that isn't a favourite: its newest expansion, e.g. Seaside for Base and Seaside */
	private static String getMainGroup(GameType type) {
		return Collections.max(type.getExpansions()).name();
	}

	/** @return e.g. "Reach for Tomorrow + Base" in the group Seaside, "Reach for Tomorrow · Base + Seaside" in the favourites */
	private String getPresetLabel(GameType type, String group) {
		ArrayList<Expansion> others = new ArrayList<Expansion>(type.getExpansions());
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
		ArrayList<MyCard> cards = new ArrayList<MyCard>();
		ArrayList<MyCard> extras = new ArrayList<MyCard>();
		for (Card c : cardSet.getCards()) {
			if (c.equals(Cards.potion))
				continue; // some presets list it, but it isn't a Kingdom card
			boolean isExtra = c.is(Type.Event) || c.is(Type.Project) || c.is(Type.Landmark) || c.is(Type.Way);
			(isExtra ? extras : cards).add(makePreviewCard(c, false));
		}
		if (cardSet.getBaneCard() != null)
			extras.add(makePreviewCard(cardSet.getBaneCard(), true));
		Collections.sort(cards, new MyCard.CardCostNameComparator());

		mPresetCards.clear();
		for (MyCard c : cards)
			mPresetCards.addCard(c);
		mPresetExtras.clear();
		for (MyCard c : extras)
			mPresetExtras.addCard(c);
		mGameCards.setText(Strings.getCardSetNotes(cardSet));
		updateVisibility();
	}

	private static MyCard makePreviewCard(Card card, boolean isBane) {
		// The ID is the position in a running game. This one is never in use, so that the cost isn't taken from the last game.
		MyCard c = RemotePlayer.makeMyCard(card, Integer.MAX_VALUE, isBane, false, false, false, true);
		Strings.localizeMyCard(c);
		return c;
	}

	/** Selects the player that was used last time, or nobody */
	private void selectPlayer(Spinner spinner, ArrayAdapter<String> adapter, String pref) {
		int position = adapter.getPosition(mPrefs.getString(pref, getString(R.string.none_game_start)));
		// "None" is saved in the language of that time, so it isn't found after changing the language. It is the last item.
		spinner.setSelection(position >= 0 ? position : adapter.getCount() - 1);
	}

	private Expansion getBaseEdition() {
		return Expansion.valueOf(mPrefs.getString("base_set_edition", "Base2E"));
	}

	private Expansion getIntrigueEdition() {
		return Expansion.valueOf(mPrefs.getString("intrigue_edition", "Intrigue2E"));
	}

	private void initListeners() {
		mNonKingdomDefaultCheckbox.setOnClickListener(new OnClickListener() {
			@Override
			public void onClick(View v) {
				updateVisibility();
			}
		});
		mCombineMaxSidewaysCardsCheckbox.setOnClickListener(new OnClickListener() {
			@Override
			public void onClick(View v) {
				updateVisibility();
			}
		});
		mRandomAllCheckbox.setOnClickListener(new OnClickListener() {
			@Override
			public void onClick(View v) {
				updateVisibility();
			}
		});
		mRandomPlayersCheckbox.setOnClickListener(new OnClickListener() {
			@Override
			public void onClick(View v) {
				updatePlayersVisibility();
			}
		});
		for (ToggleButton button : completeSets.values()) {
			button.setOnCheckedChangeListener(coreSetsListener);
		}
		mRandomPromo.setOnCheckedChangeListener((button, checked) -> refreshRandomPreview());
		// Another option draws the cards of a random game again
		OnItemSelectedListener redraw = new OnItemSelectedListener() {
			@Override
			public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
				refreshRandomPreview();
			}

			@Override
			public void onNothingSelected(AdapterView<?> parent) {
			}
		};
		for (Spinner spinner : new Spinner[] { mPlatColonySpinner, mSheltersSpinner, mRandomSidewaysCardsSpinner, mRandomEventsSpinner,
				mRandomProjectsSpinner, mRandomLandmarksSpinner, mRandomWaysSpinner, mRandomLimitExpansionsSpinner,
				mRandomExpansionsAllocationSpinner })
			spinner.setOnItemSelectedListener(redraw);
	}

	private int getNumChecked() {
		int num = 0;
		for (ToggleButton button : completeSets.values()) {
			num += button.isChecked() ? 1 : 0;
		}
		return num;
	}

	private OnCheckedChangeListener coreSetsListener = new OnCheckedChangeListener() {
		@Override
		public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
			if (isChecked) {
				enableAll();
			} else if (getNumChecked() == 1) {
				disableFirstSelected();
			}
			refreshRandomPreview();
		}
	};

	private void enableAll() {
		for (ToggleButton button : completeSets.values()) {
			if (!button.isEnabled()) {
				button.setEnabled(true);
			}
		}
	}

	private void disableFirstSelected() {
		for (ToggleButton button : completeSets.values()) {
			if (button.isChecked()) {
				button.setEnabled(false);
				break;
			}
		}
	}

	private int chanceToPos(int percentChance) {
		switch (percentChance) {
		case -1:
			return 0;
		case 100:
			return 1;
		case 0:
			return 2;
		case 25:
			return 3;
		case 50:
			return 4;
		case 75:
			return 5;
		}
		return 0;
	}

	private int posToChance(int pos) {
		switch (pos) {
		case 0:
			return -1;
		case 1:
			return 100;
		case 2:
			return 0;
		case 3:
			return 25;
		case 4:
			return 50;
		case 5:
			return 75;
		}
		return -1;
	}
	
	private int posToNumSideways(int pos) {
		return pos - MAX_NUM_MAX_SIDEWAYS_CARDS;
	}

	private int numSidewaysToPos(int numSideways) {
		return numSideways + MAX_NUM_MAX_SIDEWAYS_CARDS;
	}
	
	private ExpansionAllocation posToAllocation(int pos) {
		return ExpansionAllocation.values()[pos];
	}
	
	private int allocationToPos(ExpansionAllocation ea) {
		return Arrays.asList(ExpansionAllocation.values()).indexOf(ea);
	}
	
	private void updateVisibility() {
		int randomVisibility = mGameType == TypeOptions.RANDOM ? View.VISIBLE : View.GONE;
		mRandomOptionsLayout.setVisibility(randomVisibility);
		mNonKingdomCardOptionsLayout.setVisibility(mNonKingdomDefaultCheckbox.isChecked() ? View.GONE : View.VISIBLE);
		mSelectExpansionLayout.setVisibility(mRandomAllCheckbox.isChecked() ? View.GONE : View.VISIBLE);
		boolean combineSideways = mCombineMaxSidewaysCardsCheckbox.isChecked();
		mSidewaysCardsAmountLayout.setVisibility(combineSideways ? View.VISIBLE : View.GONE);
		mSidewaysCardsAmountsLayout.setVisibility(combineSideways ? View.GONE : View.VISIBLE);

		mPresetChoice.setVisibility(mGameType == TypeOptions.PRESET ? View.VISIBLE : View.GONE);
		// The cards of a preset, or of a random game before it starts
		boolean random = mGameType == TypeOptions.RANDOM && mRandomKingdom != null;
		int previewVisibility = mGameType == TypeOptions.PRESET || random ? View.VISIBLE : View.GONE;
		mPresetCardsGrid.setVisibility(previewVisibility);
		mPresetExtrasGrid.setVisibility(mPresetExtras.getCount() > 0 ? previewVisibility : View.GONE);
		mGameCards.setVisibility(mGameCards.length() > 0 ? previewVisibility : View.GONE);
		mPresetExpansion.setVisibility(mGameType == TypeOptions.PRESET && mPresetExpansionText.length() > 0 ? View.VISIBLE : View.GONE);
		mRandomPreviewButtons.setVisibility(random ? View.VISIBLE : View.GONE);
		refreshRandomPreview();

		int includeCardsVisibility = mGameType == TypeOptions.PRESET || mGameType == TypeOptions.RANDOM ? View.VISIBLE : View.GONE;
		mPlatColonyLayout.setVisibility(includeCardsVisibility);
		mSheltersLayout.setVisibility(includeCardsVisibility);

	}

	private void updatePlayersVisibility() {
		mRandomPlayersLayout.setVisibility(mRandomPlayersCheckbox.isChecked() ? View.VISIBLE : View.GONE);
		for (LinearLayout layout : mPlayersLayout) {
			layout.setVisibility(!mRandomPlayersCheckbox.isChecked() ? View.VISIBLE : View.GONE);
		}
		updatePeople();
	}

	/** A field for the name of player 2 to 6, next to the list. It is only there when the player is a person. */
	private EditText newNameField(LinearLayout row, final int player) {
		final EditText field = new EditText(getActivity());
		field.setSingleLine();
		field.setFilters(new InputFilter[] { new InputFilter.LengthFilter(MAX_NAME_LENGTH) });
		field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
		field.setText(mPrefs.getString("gameName" + player, ""));
		field.addTextChangedListener(new TextWatcher() {
			@Override
			public void beforeTextChanged(CharSequence s, int start, int count, int after) {
			}

			@Override
			public void onTextChanged(CharSequence s, int start, int before, int count) {
			}

			@Override
			public void afterTextChanged(Editable s) {
				mPrefs.edit().putString("gameName" + player, s.toString()).apply();
				field.setError(null);
			}
		});
		row.addView(field, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
		return field;
	}

	/** Shows the name fields of the people, and what the first player is called with them. */
	private void updatePeople() {
		if (mPlayerSpinners == null)
			return;
		boolean others = false;
		for (int i = 0; i < mPlayerSpinners.length; i++) {
			boolean person = !mRandomPlayersCheckbox.isChecked() && HUMANPLAYER.equals(mPlayerSpinners[i].getSelectedItem());
			mPlayerNames[i].setVisibility(person ? View.VISIBLE : View.GONE);
			mPlayerNames[i].setHint(getDefaultName(i + 2));
			others |= person || isNetworkSeat(i);
		}
		((TextView) mView.findViewById(R.id.txtPlayer1Name)).setText(GameActivity.getOwnerName(getActivity(), others));
	}

	private String getDefaultName(int player) {
		return getString(R.string.player) + " " + player;
	}

	/** @return the name of player 2 to 6, if it is a person: what was typed, without what can't be in a saved game */
	private String getPersonName(int i) {
		String name = mPlayerNames[i].getText().toString().replaceAll("[\\t\\n\\r|]", " ").trim();
		return name.isEmpty() ? getDefaultName(i + 2) : name;
	}

	/**
	 * Every player needs a name of their own, so that the table and the statistics can tell them apart.
	 * @return false if a name is taken, then its field shows that
	 */
	private boolean checkNames() {
		if (mRandomPlayersCheckbox.isChecked())
			return true;
		ArrayList<String> taken = new ArrayList<String>();
		for (String player : PLAYERTYPES)
			taken.add(player.replace(" (AI)", "").toLowerCase(Locale.ROOT));
		boolean others = false, network = false;
		for (int i = 0; i < mPlayerSpinners.length; i++) {
			others |= HUMANPLAYER.equals(mPlayerSpinners[i].getSelectedItem());
			network |= isNetworkSeat(i);
		}
		if (others && network) {
			// One person per phone in a network game: the others would see each other's cards here
			Toast.makeText(getActivity(), R.string.network_one_per_phone, Toast.LENGTH_LONG).show();
			return false;
		}
		taken.add(GameActivity.getOwnerName(getActivity(), others || network).toLowerCase(Locale.ROOT));
		for (int i = 0; i < mPlayerSpinners.length; i++) {
			if (!HUMANPLAYER.equals(mPlayerSpinners[i].getSelectedItem()))
				continue;
			String name = getPersonName(i).toLowerCase(Locale.ROOT);
			if (taken.contains(name)) {
				mPlayerNames[i].setError(getString(R.string.name_taken));
				mPlayerNames[i].requestFocus();
				return false;
			}
			taken.add(name);
		}
		return true;
	}

	/** @return whether player i + 2 is a person on another phone */
	private boolean isNetworkSeat(int i) {
		return !mRandomPlayersCheckbox.isChecked() && NetPlay.NETWORK_PLAYER.equals(mPlayerSpinners[i].getSelectedItem());
	}

	/** Adds player 2 to 6 to the start command, and keeps the choice for the next game. */
	private void addPlayer(ArrayList<String> command, SharedPreferences.Editor edit, int i) {
		String player = (String) mPlayerSpinners[i].getSelectedItem();
		edit.putString("gamePref" + (i + 2), player);
		command.add(HUMANPLAYER.equals(player) ? PERSON_PREFIX + getPersonName(i) : player);
	}


	/**
	 * Adds the arguments of a random game, as the options on the page are set.
	 * @param edit keeps the options for the next time when it is committed
	 */
	private void addRandomArgs(ArrayList<String> strs, SharedPreferences.Editor edit) {
		GameType g = GameType.Random;
		String gameTypeString = g.toString();
		if (!mRandomAllCheckbox.isChecked()) {
			for (Expansion set : completeSets.keySet()) {
				if (completeSets.get(set).isChecked()) {
					gameTypeString += "-" + set;
				}
			}
			if (mRandomPromo.isChecked()) {
				gameTypeString += "-" + Expansion.Promo;
			}
		}
		strs.add(gameTypeString);
		if (mRandomAllCheckbox.isChecked()) {
			String exclusions = "";
			if (getBaseEdition() == Expansion.Base) {
				exclusions += "-" + Expansion.Base2E + "-" + Expansion.BaseAll;
			} else if (getBaseEdition() == Expansion.Base2E) {
				exclusions += "-" + Expansion.Base + "-" + Expansion.BaseAll;
			} else {
				exclusions += "-" + Expansion.Base + "-" + Expansion.Base2E;
			}
			if (getIntrigueEdition() == Expansion.Intrigue) {
				exclusions += "-" + Expansion.Intrigue2E + "-" + Expansion.IntrigueAll;
			} else if (getIntrigueEdition() == Expansion.Intrigue2E) {
				exclusions += "-" + Expansion.Intrigue + "-" + Expansion.IntrigueAll;
			} else {
				exclusions += "-" + Expansion.Intrigue + "-" + Expansion.Intrigue2E;
			}
			if (exclusions.length() > 0) {
				strs.add("-randomexcludes" + exclusions);
			}
		}
		
		boolean defaultNonKingdomCards = mNonKingdomDefaultCheckbox.isChecked();
		edit.putBoolean(RANDOM_DEFAULT_NON_KINGDOM_CARDS_PREF, defaultNonKingdomCards);
		
		if (defaultNonKingdomCards) {
			strs.add("-eventcards" + -DEFAULT_MAX_RANDOM_SIDEWAYS);
		} else {
			int platColonyChance = posToChance(mPlatColonySpinner.getSelectedItemPosition());
			if (platColonyChance != -1) {
				strs.add("-platcolony" + platColonyChance);
			}
			edit.putInt(PLAT_COLONY_PREF, platColonyChance);

			int sheltersChance = posToChance(mSheltersSpinner.getSelectedItemPosition());
			if (sheltersChance != -1) {
				strs.add("-useshelters" + sheltersChance);
			}
			edit.putInt(SHELTERS_PREF, sheltersChance);
			
			edit.putBoolean(RANDOM_COMBINE_SIDEWAYS_CARDS_PREF, mCombineMaxSidewaysCardsCheckbox.isChecked());
			if (mCombineMaxSidewaysCardsCheckbox.isChecked()) {
				int numSideways = posToNumSideways(mRandomSidewaysCardsSpinner.getSelectedItemPosition());
				if (numSideways != 0) {
					strs.add("-eventcards" + numSideways);
				}
				edit.putInt(RANDOM_NUM_SIDEWAYS_CARDS_PREF, numSideways);
			} else {
				strs.add("-splitmaxsidewayscards");
				int numEvents = posToNumSideways(mRandomEventsSpinner.getSelectedItemPosition());
				if (numEvents != 0) {
					strs.add("-eventcards" + numEvents);
				}
				int numProjects = posToNumSideways(mRandomProjectsSpinner.getSelectedItemPosition());
				if (numProjects != 0) {
					strs.add("-projectcards" + numProjects);
				}
				int numLandmarks = posToNumSideways(mRandomLandmarksSpinner.getSelectedItemPosition());
				if (numLandmarks != 0) {
					strs.add("-landmarkcards" + numLandmarks);
				}
				int numWays = posToNumSideways(mRandomWaysSpinner.getSelectedItemPosition());
				if (numWays != 0) {
					strs.add("-waycards" + numWays);
				}
				edit.putInt(RANDOM_NUM_EVENTS_PREF, numEvents);
				edit.putInt(RANDOM_NUM_PROJECTS_PREF, numProjects);
				edit.putInt(RANDOM_NUM_LANDMARKS_PREF, numLandmarks);
				edit.putInt(RANDOM_NUM_WAYS_PREF, numWays);
			}
		
			boolean keepSidewaysWithExpansion = mKeepSidewaysCardsWithExpansionCheckbox.isChecked();
			edit.putBoolean(RANDOM_SIDEWAYS_CARDS_WITH_EXPANSION_PREF, keepSidewaysWithExpansion);
			if (keepSidewaysWithExpansion) {
				strs.add("-sidewayscardswithexpansion");
			}
		}
			
		edit.putBoolean(RANDOM_ALL_CARDS_PREF, mRandomAllCheckbox.isChecked());
		
		
		
		
		for (Expansion set : completeSets.keySet()) {
			edit.putBoolean(RANDOM_USE_SET_PREFIX + set, completeSets.get(set).isChecked());
		}
		edit.putBoolean(RANDOM_USE_SET_PREFIX + Expansion.Promo, mRandomPromo.isChecked());
		
		int limitExpansions = mRandomLimitExpansionsSpinner.getSelectedItemPosition();
		edit.putInt(RANDOM_LIMIT_EXPANSIONS_PREF, limitExpansions);
		if (limitExpansions != 0)
			strs.add("-limitrandom" + limitExpansions);
		
		ExpansionAllocation ea = posToAllocation(mRandomExpansionsAllocationSpinner.getSelectedItemPosition());
		edit.putString(RANDOM_EXPANSION_ALLOCATION_PREF, ea.name());
		if (ea != ExpansionAllocation.Random) {
			strs.add("-randomallocation" + ea.name());
		}
	}

	/** Draws the cards of a random game again when its options have changed, and shows them. */
	private void refreshRandomPreview() {
		if (mGameType != TypeOptions.RANDOM || !mOptionsReady)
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
		if (!checkNames())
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

		edit.putBoolean(RANDOM_PLAYERS, mRandomPlayersCheckbox.isChecked());
		edit.putInt(PROBABILITY_PLAYERS_PREFIX + "_2", mProbability_2_players.getProgress());
		edit.putInt(PROBABILITY_PLAYERS_PREFIX + "_3_4", mProbability_3_4_players.getProgress());
		edit.putInt(PROBABILITY_PLAYERS_PREFIX + "_5_6", mProbability_5_6_players.getProgress());

		String str = HUMANPLAYER;
		strs.add(str);

		if (mRandomPlayersCheckbox.isChecked()) {
			str = Player.RANDOM_AI;

			Random rn = new Random();
			int max = mProbability_2_players.getProgress() + (2 * mProbability_3_4_players.getProgress()) + (2 * mProbability_5_6_players.getProgress());
			int aiPlayers = 0;
			if (max <= 0) {
				aiPlayers = rn.nextInt(4) + 1;
			} else {
				aiPlayers = 1;
				int value = rn.nextInt(max);

				for (int i = 2; i <= 6; i++) {
					SeekBar seekBar;
					if (i == 2) {
						seekBar = mProbability_2_players;
					} else if (i <= 4) {
						seekBar = mProbability_3_4_players;
					} else {
						seekBar = mProbability_5_6_players;
					}

					if (seekBar.getProgress() == 0) {
						continue;
					}
					if (value < seekBar.getProgress()) {
						aiPlayers = i - 1;
						break;
					}
					value -= seekBar.getProgress();
				}
			}

			for (int i = 1; i <= aiPlayers; i++) {
				strs.add(str);
			}

		} else {
			for (int i = 0; i < mPlayerSpinners.length; i++)
				addPlayer(strs, edit, i);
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
		} else if (parent.getItemAtPosition(pos) == getResources().getString(R.string.game_type_specified)) {
			mGameType = TypeOptions.SPECIFIED;
		}
		// The same grids show the cards of a preset or of a random game
		if (mGameType == TypeOptions.PRESET)
			showPreset();
		else if (mGameType == TypeOptions.RANDOM)
			showRandomPreview();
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
