package com.mehtank.androminion.ui;

import java.util.List;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ToggleButton;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardImages;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.RemotePlayer;

/**
 * The score of a player at the end of the game. A tap shows where the points come from.
 */
/**
 * A player's box on the game-over screen. A tap anywhere in it, or on Card counts, selects the player, see
 * GameTable.selectFinal(): the box opens with where the points come from and all the player's cards, and the board
 * shows how many of each card the player has.
 */
public class FinalView extends LinearLayout {
	private static final String TAG = "FinalView";
	private static final String CLOSED = "  \u25be", OPEN = "  \u25b4";
	
	private GameTable gt;
	private int[] cardCounts, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens;
	private int[][][] tokens;
	private int[][] perPlayerTokens;

	private final int vp, numTurns, numCards;
	public ToggleButton showCards;
	private final ViewGroup pointsView;
	private final TextView details;
	private final String summary;
	private boolean open;
	/** The player's cards, made when the box opens the first time */
	private LinearLayout cards;

	public FinalView(Context context, GameTable gt, String nameStr, int numTurns, int[] embargos, int[] pileVpTokens, int[] pileDebtTokens, int[] pileTradeRouteTokens, int[][][] tokens, int[][] perPlayerTokens, int numCards, int[] cardCounts, int vp, boolean winner, List<Strings.Points> points) {
		super(context);
		setOrientation(VERTICAL);
		setBackgroundResource(R.drawable.score_row);
		int padding = (int) (10 * getResources().getDisplayMetrics().density);
		setPadding(padding + padding / 2, padding, padding, padding);

		this.gt = gt;
		this.embargos = embargos;
		this.pileVpTokens = pileVpTokens;
		this.pileDebtTokens = pileDebtTokens;
		this.pileTradeRouteTokens = pileTradeRouteTokens;
		this.tokens = tokens;
		this.perPlayerTokens = perPlayerTokens;
		this.cardCounts = cardCounts;
		this.vp = vp;
		this.numTurns = numTurns;
		this.numCards = numCards;

		LayoutInflater.from(context).inflate(R.layout.view_final, this, true);
		TextView name = (TextView) findViewById(R.id.name);
		// The name and the points, below them the turns and cards, each in the form its number needs
		Resources resources = context.getResources();
		name.setText(resources.getQuantityString(R.plurals.final_points, vp, nameStr, vp));
		details = (TextView) findViewById(R.id.details);
		summary = context.getString(R.string.final_details,
				resources.getQuantityString(R.plurals.final_turns, numTurns, numTurns),
				resources.getQuantityString(R.plurals.final_cards, numCards, numCards));
		pointsView = (ViewGroup) findViewById(R.id.points);
		boolean pictures = CardView.hasPictures(context);
		for (Strings.Points p : points)
			addPoints(pointsView, p, pictures);
		details.setText(summary + CLOSED);
		setOnClickListener(v -> gt.selectFinal(this));
		if (winner) {
			setActivated(true); // gold edge, see score_row.xml
			TypedValue accent = new TypedValue();
			context.getTheme().resolveAttribute(R.attr.accentColor, accent, true);
			name.setTextColor(accent.data);
		}
		
		showCards = (ToggleButton) findViewById(R.id.showCards);
		showCards.setOnClickListener(v -> gt.selectFinal(this));
	}

	boolean isOpen() {
		return open;
	}

	/** Opens the box with the points and the cards and marks Card counts, or closes it */
	void setOpen(boolean open) {
		this.open = open;
		pointsView.setVisibility(open ? VISIBLE : GONE);
		details.setText(summary + (open ? OPEN : CLOSED));
		showCards.setChecked(open);
		if (open && cards == null)
			addCards();
		if (cards != null)
			cards.setVisibility(open ? VISIBLE : GONE);
	}

	/** The board shows how many of each card this player has */
	void showOnBoard() {
		gt.setSupplySizes(cardCounts, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens, tokens, perPlayerTokens);
	}

	/** All the player's cards, the most expensive first, as small tiles below the points */
	private void addCards() {
		java.util.List<MyCard> owned = new java.util.ArrayList<MyCard>();
		for (int id = 0; id < cardCounts.length; id++) {
			if (cardCounts[id] > 0)
				owned.add(GameTableViews.intToMyCard(id));
		}
		java.util.Collections.sort(owned, java.util.Collections.reverseOrder(new MyCard.CardCostNameComparator()));
		java.util.Map<Integer, Integer> counts = new java.util.LinkedHashMap<Integer, Integer>();
		for (MyCard card : owned)
			counts.put(card.id, cardCounts[card.id]);

		cards = new LinearLayout(getContext());
		cards.setOrientation(VERTICAL);
		TextView heading = new TextView(getContext());
		heading.setText(getContext().getString(R.string.pile_all, numCards));
		heading.setTextColor(details.getCurrentTextColor());
		heading.setTextSize(14);
		heading.setPadding(0, dp(10), 0, 0);
		cards.addView(heading);
		int width = getWidth() - getPaddingLeft() - getPaddingRight();
		if (width <= 0)
			width = getResources().getDisplayMetrics().widthPixels - dp(48);
		CardTiles.addRows(getContext(), cards, counts, width, dp(8));
		addView(cards);
	}

	private int dp(int dp) {
		return Math.round(dp * getResources().getDisplayMetrics().density);
	}

	/** A row: the picture of the card in the Images style, its name, "2 × 3" points and the total */
	private void addPoints(ViewGroup parent, Strings.Points points, boolean pictures) {
		View row = LayoutInflater.from(getContext()).inflate(R.layout.view_final_points, parent, false);
		((TextView) row.findViewById(R.id.source)).setText(points.name);
		TextView each = (TextView) row.findViewById(R.id.each);
		each.setText(points.getCountText());
		each.setCompoundDrawablesWithIntrinsicBounds(0, 0, points.isEven() ? R.drawable.symbol_vp : 0, 0);
		each.setVisibility(points.copies > 0 ? VISIBLE : GONE);
		((TextView) row.findViewById(R.id.count)).setText(String.valueOf(points.total));
		ImageView picture = (ImageView) row.findViewById(R.id.picture);
		if (pictures) {
			// The victory tokens get their symbol, and a row without a picture keeps the space, so that the names line up
			Bitmap art = points.card != null ? getArt(points.card) : null;
			if (art != null) {
				picture.setImageBitmap(art);
			} else if (points.card == null) {
				picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
				picture.setImageResource(R.drawable.symbol_vp);
			}
			picture.setVisibility(art != null || points.card == null ? VISIBLE : INVISIBLE);
		}
		parent.addView(row);
	}

	/** @return the part of the card's picture that the tiles show, or null if there is none */
	private Bitmap getArt(Card card) {
		MyCard c = RemotePlayer.makeMyCard(card, Integer.MAX_VALUE, false, false, false, false, true);
		CardImages.Art art = CardImages.getArt(getContext(), c);
		if (art == null)
			return null;
		Rect part = art.part;
		return Bitmap.createBitmap(art.image, part.left, part.top, part.width(), part.height());
	}

	/** @return whether this player did better: more points, or as many points in fewer turns */
	boolean isBetterThan(FinalView other) {
		return vp > other.vp || vp == other.vp && numTurns < other.numTurns;
	}

}
