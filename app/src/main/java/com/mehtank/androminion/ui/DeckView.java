package com.mehtank.androminion.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.View.OnLongClickListener;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.preference.PreferenceManager;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.Fonts;
import com.vdom.comms.GameStatus.JourneyTokenState;

public class DeckView extends RelativeLayout implements OnLongClickListener {
	private static final String TAG = "DeckView";
	
	private TextView name;
	private TextView pirates;
	private TextView victoryTokens;
	private TextView debtTokens;
	private TextView guildsCoinTokens;
	private TextView villagerTokens;
	private TextView journeyToken;
	private TextView minusOneCoinToken;
	private TextView minusOneCardToken;
	private TextView deluded;
	private TextView envious;
	private TextView lostInTheWoods;
	private TextView miserable;
	private TextView twiceMiserable;
	private TextView flag;
	private TextView horn;
	private TextView key;
	private TextView lantern;
	private TextView treasureChest;
	private LinearLayout counts;
	private View statusIcons;
	private TextView countsHand;
	/** The row of the person who has the device: only the points, the rest is in the top bar */
	private boolean ownRow;
	private TextView countsCards;
	/** How many cards in the hand are Stashes, which everyone can see by their back */
	private TextView countsStashes;
	private TextView countsVp;
	private TextView vpChangeText;
	private VpChange vpChange;
	/** The space for the changed points of any player, see setColumns() */
	private int changeWidth;
	private Runnable onColumnsChange;
	/** The name may take this part of the row at most, see setColumns() */
	private static final float NAME_PART = 0.3f;
	private int nameWidth;
	
	private String nameStr;
	private int turns;
	private int deckSize;
	private boolean stashOnDeck;
	private int handSize;
	private int stashesInHand;
	private int numCards;
	private int vp;
	private int numPirateTokens;
	private int numVictoryTokens;
	private int numDebtTokens;
	private int numCoinTokens;
	private int numVillagerTokens;
	private boolean hasMinusOneCardToken;
	private boolean hasMinusOneCoinToken;
	private JourneyTokenState journeyTokenState;
	private boolean hasDeluded;
	private boolean hasEnvious;
	private boolean hasLostInTheWoods;
	private boolean hasMiserable;
	private boolean hasTwiceMiserable;
	private boolean hasFlag;
	private boolean hasHorn;
	private boolean hasKey;
	private boolean hasLantern;
	private boolean hasTreasureChest;
	private boolean isCurrentTurn;
	
	private int textColor;
	private int accentColor;
	private int stashColor;

	/** The tint of a row: strong enough to tell the players apart, light enough for the text on it */
	private static final int TINT_ALPHA = 0x30;
	private static final int TINT_CORNER_DP = 5, TINT_GAP_DP = 1, TINT_PADDING_DP = 6;
	private int tint = Color.TRANSPARENT;

	private boolean showCardCounts = true;
	private boolean showVp = false;

	

	public DeckView(Context context) {
		this(context, null);
	}

	public DeckView(Context context, AttributeSet attrs) {
		super(context, attrs);

        LayoutInflater.from(context).inflate(R.layout.view_deck, this, true);
		name = (TextView) findViewById(R.id.name);
		pirates = (TextView) findViewById(R.id.pirates);
		victoryTokens = (TextView) findViewById(R.id.victoryTokens);
		debtTokens = (TextView) findViewById(R.id.debtTokens);
		guildsCoinTokens = (TextView) findViewById(R.id.guildsCoinTokens);
		villagerTokens = (TextView) findViewById(R.id.villagerTokens);
		journeyToken = (TextView) findViewById(R.id.journeyToken);
		minusOneCoinToken = (TextView) findViewById(R.id.minusOneCoinToken);
		minusOneCardToken = (TextView) findViewById(R.id.minusOneCardToken);
		deluded = (TextView) findViewById(R.id.deluded);
		envious = (TextView) findViewById(R.id.envious);
		lostInTheWoods = (TextView) findViewById(R.id.lostInTheWoods);
		miserable = (TextView) findViewById(R.id.miserable);
		twiceMiserable = (TextView) findViewById(R.id.twiceMiserable);
		flag = (TextView) findViewById(R.id.flag);
		horn = (TextView) findViewById(R.id.horn);
		key = (TextView) findViewById(R.id.key);
		lantern = (TextView) findViewById(R.id.lantern);
		treasureChest = (TextView) findViewById(R.id.treasureChest);
		LinearLayout labels = (LinearLayout) findViewById(R.id.labels);
		labels.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
			if (right - left != oldRight - oldLeft && labels.getChildCount() > 0)
				labels.post(() -> CardAnimator.hideOldLabels(labels)); // e.g. a token has taken some of the space
		});
		counts = (LinearLayout) findViewById(R.id.counts);
		// The symbols grow over the edge of the row for a moment when their numbers change
		setClipChildren(false);
		((LinearLayout) findViewById(R.id.row)).setClipChildren(false);
		counts.setClipChildren(false);
		statusIcons = findViewById(R.id.statusIcons);
		countsHand = (TextView) findViewById(R.id.countsHand);
		countsCards = (TextView) findViewById(R.id.countsCards);
		countsVp = (TextView) findViewById(R.id.countsVp);
		countsStashes = (TextView) findViewById(R.id.countsStashes);
		vpChangeText = (TextView) findViewById(R.id.vpChange);
		vpChange = new VpChange(countsVp, vpChangeText, () -> {
			if (onColumnsChange != null)
				onColumnsChange.run();
		});

        if(!PreferenceManager.getDefaultSharedPreferences(context).getBoolean("card_counts", true)) {
            showCardCounts = false;
            counts.setVisibility(GONE);
        }
        
        if(PreferenceManager.getDefaultSharedPreferences(context).getBoolean("vp_counter", true)) {
            showVp = true;
        }
        
        TypedValue typedValue = new TypedValue();
		context.getTheme().resolveAttribute(R.attr.stashTextColor, typedValue, true);
		stashColor = typedValue.data;
		countsStashes.setTextColor(stashColor);
		
		context.getTheme().resolveAttribute(R.attr.tableTextColor, typedValue, true);
		textColor = typedValue.data;
		context.getTheme().resolveAttribute(R.attr.accentColor, typedValue, true);
		accentColor = typedValue.data;
		
		setOnLongClickListener(this);
	}

	/** @param listener is told when the row needs other columns, see getColumns() */
	public void setOnColumnsChange(Runnable listener) {
		onColumnsChange = listener;
	}

	/** @param own whether this is the row of the person who has the device */
	public void setRow(boolean own) {
		this.ownRow = own;
	}

	/** @param color the player's colour, of which the row gets a light tint */
	public void setTint(int color) {
		if (color == tint)
			return;
		tint = color;
		float density = getResources().getDisplayMetrics().density;
		GradientDrawable background = new GradientDrawable();
		background.setColor(Color.argb(TINT_ALPHA, Color.red(color), Color.green(color), Color.blue(color)));
		background.setCornerRadius(TINT_CORNER_DP * density);
		int gap = Math.round(TINT_GAP_DP * density), padding = Math.round(TINT_PADDING_DP * density);
		setBackground(new InsetDrawable(background, 0, gap, 0, gap));
		setPadding(padding, gap, padding, gap); // the background has set its own
	}

	public void set(String nameStr, int turns, int deckSize, boolean stashOnDeck, int handSize, int stashesInHand, int numCards, int vp, 
			int pt, int vt, int dt, int gct, int villagers,
			boolean minusOneCoinTokenOn, boolean minusOneCardTokenOn, JourneyTokenState journeyTokenState, 
			boolean hasDeluded, boolean hasEnvious, boolean hasLostInTheWoods, boolean hasMiserable, boolean hasTwiceMiserable,
			boolean hasFlag, boolean hasHorn, boolean hasKey, boolean hasLantern, boolean hasTreasureChest,
			boolean highlight, boolean showColor, int color) {
		this.nameStr = nameStr == null ? "" : nameStr; // it can follow a moment after the first status
		this.turns = turns;
		this.deckSize = deckSize;
		this.stashOnDeck = stashOnDeck;
		this.handSize = handSize;
		this.stashesInHand = stashesInHand;
		boolean known = this.numCards > 0; // these are not the first numbers of the game
		if (known && numCards > this.numCards)
			popCards();
		this.numCards = numCards;
		this.vp = vp;
		this.hasMinusOneCardToken = minusOneCardTokenOn;
		this.hasMinusOneCoinToken = minusOneCoinTokenOn;
		this.journeyTokenState = journeyTokenState;
		this.hasDeluded = hasDeluded;
		this.hasEnvious = hasEnvious;
		this.hasLostInTheWoods = hasLostInTheWoods;
		this.hasMiserable = hasMiserable;
		this.hasTwiceMiserable = hasTwiceMiserable;
		this.hasFlag = hasFlag;
		this.hasHorn = hasHorn;
		this.hasKey = hasKey;
		this.hasLantern = hasLantern;
		this.hasTreasureChest = hasTreasureChest;
		this.numPirateTokens = pt;
		this.numVictoryTokens = vt;
		this.numDebtTokens = dt;
		this.numCoinTokens = gct;
		this.numVillagerTokens = villagers;
		this.isCurrentTurn = highlight;
		SpannableStringBuilder nameText = new SpannableStringBuilder(this.nameStr);
		if (showColor) // the color of the player's tokens on the piles; only behind the name, not in the whole column
			nameText.setSpan(new BackgroundColorSpan(color), 0, nameText.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
		name.setText(nameText);
		name.setTypeface(Fonts.getText(getContext(), highlight));
		name.setTextColor(highlight && !showColor ? accentColor : textColor);
		
		if (pt != 0) {
			pirates.setText(" " + pt + " ");
			pirates.setVisibility(VISIBLE);
		} else {
			pirates.setText("");
			pirates.setVisibility(GONE);
		}
        
        if (vt != 0) {
        	victoryTokens.setText(" " + vt + " ");
            victoryTokens.setVisibility(VISIBLE);
        } else {
        	victoryTokens.setText("");
            victoryTokens.setVisibility(GONE);
        }
        
        if (dt != 0) {
        	debtTokens.setText(" " + dt + " ");
        	debtTokens.setVisibility(VISIBLE);
        } else {
        	debtTokens.setText("");
        	debtTokens.setVisibility(GONE);
        }
        
        if (gct != 0) {
        	guildsCoinTokens.setText(" " + gct + " ");
            guildsCoinTokens.setVisibility(VISIBLE);
        } else {
        	guildsCoinTokens.setText("");
            guildsCoinTokens.setVisibility(GONE);
        }
        
        if (villagers != 0) {
        	villagerTokens.setText(" " + villagers + " ");
        	villagerTokens.setVisibility(VISIBLE);
        } else {
        	villagerTokens.setText("");
        	villagerTokens.setVisibility(GONE);
        }

        journeyToken.setTextColor(journeyTokenState == JourneyTokenState.FACE_UP ? Color.BLACK : Color.TRANSPARENT);
        if (journeyTokenState == null)
            journeyToken.setVisibility(GONE);
        else
            journeyToken.setVisibility(VISIBLE);
        
        
        if (minusOneCardTokenOn) {
        	minusOneCardToken.setText(" -1 ");
        	minusOneCardToken.setVisibility(VISIBLE);
        } else {
        	minusOneCardToken.setText("");
        	minusOneCardToken.setVisibility(GONE);
        }
        
        if (minusOneCoinTokenOn) {
			minusOneCoinToken.setText(" -1 ");
        	minusOneCoinToken.setVisibility(VISIBLE);
		} else {
			minusOneCoinToken.setText("");
        	minusOneCoinToken.setVisibility(GONE);
		}
        
        if (hasDeluded) {
        	deluded.setVisibility(VISIBLE);
        } else {
        	deluded.setVisibility(GONE);
        }
        
        if (hasEnvious) {
        	envious.setVisibility(VISIBLE);
        } else {
        	envious.setVisibility(GONE);
        }
        
        if (hasLostInTheWoods) {
        	lostInTheWoods.setVisibility(VISIBLE);
        } else {
        	lostInTheWoods.setVisibility(GONE);
        }
        
        if (hasMiserable) {
			miserable.setText(" -2 ");
        	miserable.setVisibility(VISIBLE);
		} else {
			miserable.setText("");
        	miserable.setVisibility(GONE);
		}
        
        if (hasTwiceMiserable) {
			twiceMiserable.setText(" -4 ");
			twiceMiserable.setVisibility(VISIBLE);
		} else {
			twiceMiserable.setText("");
			twiceMiserable.setVisibility(GONE);
		}
        
        if (hasFlag) {
        	flag.setVisibility(VISIBLE);
        } else {
        	flag.setVisibility(GONE);
        }
        
        if (hasHorn) {
        	horn.setVisibility(VISIBLE);
        } else {
        	horn.setVisibility(GONE);
        }
        
        if (hasKey) {
        	key.setVisibility(VISIBLE);
        } else {
        	key.setVisibility(GONE);
        }
        
        if (hasLantern) {
        	lantern.setVisibility(VISIBLE);
        } else {
        	lantern.setVisibility(GONE);
        }
        
        if (hasTreasureChest) {
        	treasureChest.setVisibility(VISIBLE);
        } else {
        	treasureChest.setVisibility(GONE);
        }
        
        if(showCardCounts) {
        	Context c = getContext();
        	// The other players: cards in hand, with Stashes in their colour, and all their cards. Your own row only has
        	// the points: your deck and discard pile are in the top bar, and you see your hand.
        	countsHand.setText(String.valueOf(handSize));
        	setPileNumberSize(countsHand, COUNT_TEXT_DP);
        	countsStashes.setText(stashesInHand > 0 ? "(" + stashesInHand + ")" : "");
        	countsHand.setContentDescription(String.format(c.getString(R.string.status_hand_size), handSize)
        			+ (stashesInHand > 0 ? ", " + String.format(c.getString(R.string.status_hand_stashes), stashesInHand) : ""));
        	countsCards.setText(String.valueOf(numCards));
        	setPileNumberSize(countsCards, COUNT_TEXT_DP);
        	countsCards.setContentDescription(String.format(c.getString(R.string.status_total_cards), numCards));
        	countsVp.setVisibility(showVp ? VISIBLE : GONE);
        	countsVp.setContentDescription(String.format(c.getString(R.string.status_vp), vp));
        	vpChange.set(vp, known && showVp);
        	countsHand.setVisibility(ownRow ? GONE : VISIBLE);
        	countsCards.setVisibility(ownRow ? GONE : VISIBLE);
        }
	}
	
	/** The size of the numbers on the symbols of a row */
	static final float COUNT_TEXT_DP = 11.5f;

	/** The number on a pile, with smaller digits if it has many of them */
	static void setPileNumberSize(TextView pile, float dp) {
		int digits = pile.length();
		pile.setTextSize(TypedValue.COMPLEX_UNIT_DIP, digits < 2 ? dp : dp * (digits == 2 ? 0.93f : 0.7f));
	}

	private static final float CARDS_POP_SCALE = 1.3f;
	private static final long CARDS_POP_UP_MS = 160, CARDS_POP_DOWN_MS = 260;

	/** The number of another player's cards grows for a moment when they get one, as your deck does in the top bar */
	private void popCards() {
		if (!countsCards.isShown() || !CardView.animationsOn(getContext()))
			return;
		countsCards.animate().cancel();
		countsCards.animate().scaleX(CARDS_POP_SCALE).scaleY(CARDS_POP_SCALE).setDuration(CARDS_POP_UP_MS)
				.withEndAction(() -> countsCards.animate().scaleX(1).scaleY(1).setDuration(CARDS_POP_DOWN_MS).start()).start();
	}

	/**
	 * @return the widths that this row needs for the name, for the number of Stashes in the hand and for points that
	 *         change, 0 for one that it doesn't show. The name counts as bold, as it is during the player's turn, so that
	 *         the columns don't move all the time. The other numbers are on their symbols, which are always as wide.
	 */
	public int[] getColumns() {
		Paint bold = new Paint(name.getPaint());
		bold.setTypeface(Fonts.getText(getContext(), true));
		return new int[] { (int) Math.ceil(bold.measureText(nameStr)) + 1, showCardCounts && !ownRow ? getTextWidth(countsStashes) : 0,
				vpChange.isOpen() ? Math.max(changeWidth, getTextWidth(vpChangeText)) : 0 };
	}

	private static int getTextWidth(TextView view) {
		return view.length() == 0 ? 0 : (int) Math.ceil(view.getPaint().measureText(view.getText().toString())) + 1;
	}

	/** @param widths the widest of all rows, see getColumns() */
	public void setColumns(int[] widths) {
		if (nameWidth != widths[0]) {
			nameWidth = widths[0];
			requestLayout();
		}
		countsStashes.setVisibility(widths[1] == 0 || ownRow ? GONE : VISIBLE);
		if (countsStashes.getMinWidth() != widths[1])
			countsStashes.setMinWidth(widths[1]);
		makeSpaceForChange(widths[2]);
	}

	private static final long SPACE_MS = 180;

	/** All that is right of the labels glides to the left while the points of any player change, and then back */
	private void makeSpaceForChange(int width) {
		vpChangeText.setVisibility(width == 0 ? GONE : vpChange.isOpen() ? VISIBLE : INVISIBLE);
		if (width == changeWidth)
			return;
		boolean glides = (width == 0) != (changeWidth == 0);
		int margin = ((MarginLayoutParams) vpChangeText.getLayoutParams()).leftMargin;
		int distance = width == 0 ? -changeWidth - margin : width + margin;
		changeWidth = width;
		vpChangeText.setMinWidth(width);
		for (View view : new View[] { statusIcons, counts }) {
			view.animate().cancel();
			view.setTranslationX(glides && CardView.animationsOn(getContext()) ? view.getTranslationX() + distance : 0);
			view.animate().translationX(0).setDuration(SPACE_MS).start();
		}
	}

	/** The name is as wide as in the other rows, unless there isn't enough space for the tokens and the numbers. */
	@Override
	protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
		int width = MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight();
		if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED && width > 0) {
			int unlimited = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
			counts.measure(unlimited, unlimited);
			statusIcons.measure(unlimited, unlimited);
			int room = Math.max(width / 4, width - (counts.getVisibility() == GONE ? 0 : counts.getMeasuredWidth()) - statusIcons.getMeasuredWidth());
			int column = Math.min(room, Math.min(nameWidth, Math.round(width * NAME_PART)));
			if (name.getMaxWidth() != column)
				name.setWidth(column);
		}
		super.onMeasure(widthMeasureSpec, heightMeasureSpec);
	}

	@Override
	public boolean onLongClick(View view) {
		
		TextView textView = new TextView(view.getContext());
		int side = Math.round(24 * getResources().getDisplayMetrics().density); // under the title
		textView.setPadding(side, side / 3, side, 0);
		textView.setText(getDescription());
		new AlertDialog.Builder(view.getContext())
		.setTitle(nameStr)
		.setView(textView)
		.setPositiveButton(android.R.string.ok, null)
		.show();

	return true;
	}
	
	private String getDescription() {
		Context c = getContext();
		StringBuilder sb = new StringBuilder();
		sb.append(String.format(c.getString(R.string.status_turn_number), turns, (isCurrentTurn ? c.getString(R.string.status_current_turn) : "")));
		sb.append("\n\n");
		if(showCardCounts) {
			sb.append(String.format(c.getString(R.string.status_deck_size), deckSize, (this.stashOnDeck ? c.getString(R.string.status_stash_on_deck) : "")) + "\n");
			sb.append(String.format(c.getString(R.string.status_hand_size), handSize) + "\n");
			if (stashesInHand > 0) {
				sb.append(String.format(c.getString(R.string.status_hand_stashes), stashesInHand) + "\n");
			}
			sb.append(String.format(c.getString(R.string.status_total_cards), numCards) + "\n");
			if (showVp) {
				sb.append(String.format(c.getString(R.string.status_vp), vp) + "\n");
			}
			sb.append("\n");
		}
		if (hasMinusOneCoinToken)
			sb.append(c.getString(R.string.status_has_minus_coin_token) + "\n");
		if (hasMinusOneCardToken)
			sb.append(c.getString(R.string.status_has_minus_card_token) + "\n");
		if (journeyTokenState != null) {
			sb.append(c.getString(journeyTokenState == JourneyTokenState.FACE_UP ? R.string.status_journey_token_up : R.string.status_journey_token_down) + "\n");
		}
		if (hasDeluded)
			sb.append(c.getString(R.string.status_has_deluded) + "\n");
		if (hasEnvious)
			sb.append(c.getString(R.string.status_has_envious) + "\n");
		if (hasLostInTheWoods)
			sb.append(c.getString(R.string.status_has_lostInTheWoods) + "\n");
		if (hasMiserable)
			sb.append(c.getString(R.string.status_has_miserable) + "\n");
		if (hasTwiceMiserable)
			sb.append(c.getString(R.string.status_has_twiceMiserable) + "\n");
		if (hasFlag)
			sb.append(c.getString(R.string.status_has_flag) + "\n");
		if (hasHorn)
			sb.append(c.getString(R.string.status_has_horn) + "\n");
		if (hasKey)
			sb.append(c.getString(R.string.status_has_key) + "\n");
		if (hasLantern)
			sb.append(c.getString(R.string.status_has_lantern) + "\n");
		if (hasTreasureChest)
			sb.append(c.getString(R.string.status_has_treasureChest) + "\n");
		
		if (numCoinTokens > 0)
			sb.append(String.format(c.getString(R.string.status_coin_tokens), numCoinTokens) + "\n");
		if (numVillagerTokens > 0)
			sb.append(String.format(c.getString(R.string.status_villager_tokens), numVillagerTokens) + "\n");
		if (numPirateTokens > 0)
			sb.append(String.format(c.getString(R.string.status_pirate_tokens), numPirateTokens) + "\n");
		if (numDebtTokens > 0)
			sb.append(String.format(c.getString(R.string.status_debt_tokens), numDebtTokens) + "\n");
		if (numVictoryTokens > 0)
			sb.append(String.format(c.getString(R.string.status_victory_tokens), numVictoryTokens) + "\n");
		
		return sb.toString();
	}
}
