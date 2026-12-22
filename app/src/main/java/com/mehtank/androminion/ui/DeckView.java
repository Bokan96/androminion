package com.mehtank.androminion.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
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
import com.mehtank.androminion.util.HapticFeedback;
import com.mehtank.androminion.util.HapticFeedback.AlertType;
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
	private TextView countsDeck;
	private TextView countsHand;
	private TextView countsDiscard;
	/** For the other players: whether only the total of their cards is shown, see the setting other_players_cards */
	private boolean othersTotalOnly;
	private boolean ownRow;
	private int discardSize = -1;
	private TextView countsStashesInHand;
	private TextView countsCards;
	private TextView countsVp;
	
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
		counts = (LinearLayout) findViewById(R.id.counts);
		statusIcons = findViewById(R.id.statusIcons);
		countsDeck = (TextView) findViewById(R.id.countsDeck);
		countsHand = (TextView) findViewById(R.id.countsHand);
		countsDiscard = (TextView) findViewById(R.id.countsDiscard);
		countsStashesInHand = (TextView) findViewById(R.id.countsStashesInHand);
		countsCards = (TextView) findViewById(R.id.countsCards);
		countsVp = (TextView) findViewById(R.id.countsVp);

        if(!PreferenceManager.getDefaultSharedPreferences(context).getBoolean("card_counts", true)) {
            showCardCounts = false;
            counts.setVisibility(INVISIBLE);
        }
        
        if(PreferenceManager.getDefaultSharedPreferences(context).getBoolean("vp_counter", true)) {
            showVp = true;
        }
        othersTotalOnly = "total".equals(PreferenceManager.getDefaultSharedPreferences(context).getString("other_players_cards", "separate"));
        
        TypedValue typedValue = new TypedValue();
		context.getTheme().resolveAttribute(R.attr.stashTextColor, typedValue, true);
		stashColor = typedValue.data;
		
		context.getTheme().resolveAttribute(R.attr.tableTextColor, typedValue, true);
		textColor = typedValue.data;
		context.getTheme().resolveAttribute(R.attr.accentColor, typedValue, true);
		accentColor = typedValue.data;
		
		setOnLongClickListener(this);
	}

	/**
	 * @param own whether this is the row of the person who has the device
	 * @param discardSize the cards in the discard pile, -1 if not known
	 */
	public void setRow(boolean own, int discardSize) {
		this.ownRow = own;
		this.discardSize = discardSize;
	}

	public void set(String nameStr, int turns, int deckSize, boolean stashOnDeck, int handSize, int stashesInHand, int numCards, int vp, 
			int pt, int vt, int dt, int gct, int villagers,
			boolean minusOneCoinTokenOn, boolean minusOneCardTokenOn, JourneyTokenState journeyTokenState, 
			boolean hasDeluded, boolean hasEnvious, boolean hasLostInTheWoods, boolean hasMiserable, boolean hasTwiceMiserable,
			boolean hasFlag, boolean hasHorn, boolean hasKey, boolean hasLantern, boolean hasTreasureChest,
			boolean highlight, boolean showColor, int color) {
		this.nameStr = nameStr;
		this.turns = turns;
		this.deckSize = deckSize;
		this.stashOnDeck = stashOnDeck;
		this.handSize = handSize;
		this.stashesInHand = stashesInHand;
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
		String txt = nameStr + getContext().getString(R.string.turn_header) + turns;
		name.setText(txt);
		name.setTypeface(highlight ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
		name.setTextColor(highlight && !showColor ? accentColor : textColor);
		if (showColor) {
			name.setBackgroundColor(color);
		} else {
			name.setBackgroundColor(Color.TRANSPARENT);
		}

		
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
        	// A Stash on the deck changes the colour of its number
        	countsDeck.setText(String.valueOf(deckSize));
        	countsDeck.setTextColor(stashOnDeck ? stashColor : textColor);
        	countsDeck.setContentDescription(String.format(c.getString(R.string.status_deck_size), deckSize,
        			stashOnDeck ? c.getString(R.string.status_stash_on_deck) : ""));
        	countsHand.setText(String.valueOf(handSize));
        	countsHand.setContentDescription(String.format(c.getString(R.string.status_hand_size), handSize));
        	countsStashesInHand.setText(stashesInHand == 0 ? "" : "(" + stashesInHand + ")");
        	countsStashesInHand.setVisibility(stashesInHand == 0 ? GONE : VISIBLE);
        	countsCards.setText(String.valueOf(numCards));
        	countsCards.setContentDescription(String.format(c.getString(R.string.status_total_cards), numCards));
        	countsVp.setText(String.valueOf(vp));
        	countsVp.setContentDescription(String.format(c.getString(R.string.status_vp), vp));
        	countsVp.setVisibility(showVp ? VISIBLE : GONE);

        	// Your own row: deck, hand and all cards. The others: deck, discard pile and hand, or only all their cards.
        	boolean totalOnly = !ownRow && othersTotalOnly;
        	if (totalOnly) {
        		countsDeck.setText(String.valueOf(numCards));
        		countsDeck.setTextColor(textColor);
        		countsDeck.setContentDescription(String.format(c.getString(R.string.status_total_cards), numCards));
        	}
        	countsDiscard.setText(String.valueOf(discardSize));
        	countsDiscard.setContentDescription(String.format(c.getString(R.string.status_discard_size), discardSize));
        	countsDiscard.setVisibility(!ownRow && !totalOnly && discardSize >= 0 ? VISIBLE : GONE);
        	countsHand.setVisibility(totalOnly ? GONE : VISIBLE);
        	if (totalOnly)
        		countsStashesInHand.setVisibility(GONE);
        	countsCards.setVisibility(ownRow ? VISIBLE : GONE);
        }
	}
	
	/** A long name gets shorter, so that the tokens and the numbers next to it always fit. */
	@Override
	protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
		int width = MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight();
		if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED && width > 0) {
			int unlimited = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
			counts.measure(unlimited, unlimited);
			statusIcons.measure(unlimited, unlimited);
			int margin = ((MarginLayoutParams) statusIcons.getLayoutParams()).leftMargin;
			int max = Math.max(width / 4, width - counts.getMeasuredWidth() - statusIcons.getMeasuredWidth() - margin);
			if (name.getMaxWidth() != max)
				name.setMaxWidth(max);
		}
		super.onMeasure(widthMeasureSpec, heightMeasureSpec);
	}

	@Override
	public boolean onLongClick(View view) {
		HapticFeedback.vibrate(getContext(),AlertType.LONGCLICK);
		
		TextView textView = new TextView(view.getContext());
		textView.setPadding(15, 0, 15, 5);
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
