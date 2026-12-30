package com.mehtank.androminion.ui;

import java.util.List;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.CardImages;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.RemotePlayer;

/**
 * A player's box on the game-over screen, in the colour of the player: the name and the points with their symbol. A tap
 * selects the player, see GameTable.selectFinal(): the box gets the gold edge and the board shows how many of each
 * card the player has. A tap on the selected box opens or closes the number of cards and where the points come from.
 * The points count up along with the graph below the boxes and go back to a turn that is held there, see setHistory(),
 * and so do the selected player's cards on the board, see setCards().
 */
public class FinalView extends LinearLayout {
	private static final String TAG = "FinalView";
	private static final String CLOSED = "  \u25be", OPEN = "  \u25b4";
	private static final int SHIELD_DP = 23;

	private GameTable gt;
	private int[] cardCounts, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens;
	private int[][][] tokens;
	private int[][] perPlayerTokens;

	private final int vp, numTurns;
	/** The player's place in the game status, as GameTable.viewer */
	final int player;
	private final ViewGroup pointsView;
	private final TextView name, details, total;
	private final String nameStr;
	private final TileDrawable tile;
	/** The player's points after each of their turns, or null */
	private int[] history;
	/** See setCards() */
	private int[][] cards, gains;
	private boolean open, chosen;

	public FinalView(Context context, GameTable gt, int player, String nameStr, int numTurns, int[] embargos, int[] pileVpTokens, int[] pileDebtTokens, int[] pileTradeRouteTokens, int[][][] tokens, int[][] perPlayerTokens, int numCards, int[] cardCounts, int vp, boolean winner, List<Strings.Points> points) {
		super(context);
		setOrientation(VERTICAL);
		// As the turns in the log: a stripe and a tint in the player's colour, which is also that of the line in the graph
		float density = getResources().getDisplayMetrics().density;
		tile = new TileDrawable(density);
		int color = GameTable.getPlayerColor(getResources(), player);
		tile.setCard(CardView.getThemeColor(context, R.attr.tileColor), color, color);
		setBackground(tile);
		setPadding((int) (15 * density), (int) (5 * density), (int) (10 * density), (int) (5 * density));

		this.gt = gt;
		this.player = player;
		this.embargos = embargos;
		this.pileVpTokens = pileVpTokens;
		this.pileDebtTokens = pileDebtTokens;
		this.pileTradeRouteTokens = pileTradeRouteTokens;
		this.tokens = tokens;
		this.perPlayerTokens = perPlayerTokens;
		this.cardCounts = cardCounts;
		this.vp = vp;
		this.numTurns = numTurns;
		this.nameStr = nameStr;

		LayoutInflater.from(context).inflate(R.layout.view_final, this, true);
		name = (TextView) findViewById(R.id.name);
		// The name, and on the right the points with the symbol of the players' rows
		Resources resources = context.getResources();
		total = (TextView) findViewById(R.id.total);
		total.setText(String.valueOf(vp));
		total.setContentDescription(resources.getQuantityString(R.plurals.final_points, vp, nameStr, vp));
		Drawable shield = ContextCompat.getDrawable(context, R.drawable.symbol_vp);
		int size = Math.round(SHIELD_DP * density);
		shield.setBounds(0, 0, size * shield.getIntrinsicWidth() / shield.getIntrinsicHeight(), size);
		total.setCompoundDrawables(shield, null, null, null);
		details = (TextView) findViewById(R.id.details);
		details.setText(resources.getQuantityString(R.plurals.final_cards, numCards, numCards));
		pointsView = (ViewGroup) findViewById(R.id.points);
		boolean pictures = CardView.hasPictures(context);
		for (Strings.Points p : points)
			addPoints(pointsView, p, pictures);
		setOpen(false);
		setChosen(false);
		SoundEffects.setOnClickListener(this, v -> gt.selectFinal(this));
		if (winner) {
			// The winner's name and points are gold; the gold edge is for the selected player, see setChosen()
			TypedValue accent = new TypedValue();
			context.getTheme().resolveAttribute(R.attr.accentColor, accent, true);
			name.setTextColor(accent.data);
			total.setTextColor(accent.data);
		}
	}

	/**
	 * @param history the player's points after each of their turns, for showPointsAt()
	 * @param count whether the points start with those after the first turn, to count up to the final ones
	 */
	void setHistory(int[] history, boolean count) {
		if (history.length == 0)
			return;
		this.history = history;
		// As wide as the widest number on the way, so that the symbol stays where it is
		float widest = total.getPaint().measureText(String.valueOf(vp));
		for (int points : history)
			widest = Math.max(widest, total.getPaint().measureText(String.valueOf(points)));
		total.setMinWidth((int) Math.ceil(widest) + total.getCompoundPaddingLeft() + total.getCompoundPaddingRight());
		if (count)
			showPointsAt(0);
	}

	/** @param turn 0 for the first turn, also between two turns; after the player's last turn, the final points */
	void showPointsAt(float turn) {
		if (history == null)
			return;
		int before = (int) turn;
		float points = before >= history.length - 1 ? vp
				: history[before] + (history[before + 1] - history[before]) * (turn - before);
		total.setText(String.valueOf(Math.round(points)));
	}

	boolean isOpen() {
		return open;
	}

	/** Opens the box with the number of cards and where the points come from, or closes it */
	void setOpen(boolean open) {
		this.open = open;
		pointsView.setVisibility(open ? VISIBLE : GONE);
		details.setVisibility(open ? VISIBLE : GONE);
		name.setText(nameStr + (open ? OPEN : CLOSED));
	}

	/** @return the height without what is only there while the box is open, after it has been measured */
	int getClosedHeight() {
		return getMeasuredHeight() - (open ? pointsView.getMeasuredHeight() + details.getMeasuredHeight() : 0);
	}

	boolean isChosen() {
		return chosen;
	}

	/** The selected player gets the gold edge; the board shows their cards, see showOnBoard() */
	void setChosen(boolean chosen) {
		this.chosen = chosen;
		tile.setBorder(CardView.getThemeColor(getContext(), chosen ? R.attr.accentColor : R.attr.tileBorderColor), chosen ? 2 : 1);
	}

	/**
	 * @param cards how many of each card the player had after each of their turns, or null
	 * @param gains how many of them were new since the turn before
	 */
	void setCards(int[][] cards, int[][] gains) {
		this.cards = cards;
		this.gains = gains;
	}

	/**
	 * The board shows how many of each card this player has, or had after a turn, with those gained in it.
	 * @param turn 0 for the first turn, or -1 for the end of the game. A player with fewer turns stays at their last one.
	 */
	void showOnBoard(int turn) {
		boolean known = turn >= 0 && cards != null && turn < cards.length;
		gt.setGains(known ? gains[turn] : null);
		gt.setSupplySizes(known ? cards[turn] : cardCounts, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens, tokens, perPlayerTokens);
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
