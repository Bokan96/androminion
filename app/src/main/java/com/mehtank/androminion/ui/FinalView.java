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
import com.vdom.api.Card;
import com.vdom.comms.MyCard;
import com.vdom.core.RemotePlayer;

/**
 * A player's box on the game-over screen: the name, the points with their symbol and the number of cards. A tap
 * selects the player, see GameTable.selectFinal(): the box gets the gold edge and the board shows how many of each
 * card the player has. A tap on the selected box opens or closes where the points come from. The points count up along
 * with the graph below the boxes, see countFrom().
 */
public class FinalView extends LinearLayout {
	private static final String TAG = "FinalView";
	private static final String CLOSED = "  \u25be", OPEN = "  \u25b4";
	
	private GameTable gt;
	private int[] cardCounts, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens;
	private int[][][] tokens;
	private int[][] perPlayerTokens;

	private final int vp, numTurns, numCards;
	/** The player's place in the game status, as GameTable.viewer */
	final int player;
	private final ViewGroup pointsView;
	private final TextView details, total;
	/** The player's points after each of their turns, while they are counted; or null */
	private int[] history;
	private final String summary;
	private boolean open, chosen;

	public FinalView(Context context, GameTable gt, int player, String nameStr, int numTurns, int[] embargos, int[] pileVpTokens, int[] pileDebtTokens, int[] pileTradeRouteTokens, int[][][] tokens, int[][] perPlayerTokens, int numCards, int[] cardCounts, int vp, boolean winner, List<Strings.Points> points) {
		super(context);
		setOrientation(VERTICAL);
		setBackgroundResource(R.drawable.score_row);
		int padding = (int) (10 * getResources().getDisplayMetrics().density);
		setPadding(padding + padding / 2, padding, padding, padding);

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
		this.numCards = numCards;

		LayoutInflater.from(context).inflate(R.layout.view_final, this, true);
		TextView name = (TextView) findViewById(R.id.name);
		// The name, below it the number of cards, and on the right the points with the symbol of the players' rows
		Resources resources = context.getResources();
		name.setText(nameStr);
		total = (TextView) findViewById(R.id.total);
		total.setText(String.valueOf(vp));
		total.setContentDescription(resources.getQuantityString(R.plurals.final_points, vp, nameStr, vp));
		Drawable shield = ContextCompat.getDrawable(context, R.drawable.symbol_vp);
		int size = Math.round(24 * resources.getDisplayMetrics().density);
		shield.setBounds(0, 0, size, size);
		total.setCompoundDrawables(shield, null, null, null);
		details = (TextView) findViewById(R.id.details);
		summary = resources.getQuantityString(R.plurals.final_cards, numCards, numCards);
		pointsView = (ViewGroup) findViewById(R.id.points);
		boolean pictures = CardView.hasPictures(context);
		for (Strings.Points p : points)
			addPoints(pointsView, p, pictures);
		details.setText(summary + CLOSED);
		setOnClickListener(v -> gt.selectFinal(this));
		if (winner) {
			// The winner's name and points are gold; the gold edge is for the selected player, see score_row.xml
			TypedValue accent = new TypedValue();
			context.getTheme().resolveAttribute(R.attr.accentColor, accent, true);
			name.setTextColor(accent.data);
			total.setTextColor(accent.data);
		}
	}

	/**
	 * The points start with those after the first turn and follow showPointsAt() to the final ones.
	 * @param history the player's points after each of their turns
	 */
	void countFrom(int[] history) {
		if (history.length == 0)
			return;
		this.history = history;
		// As wide as the widest number on the way, so that the symbol stays where it is
		float widest = total.getPaint().measureText(String.valueOf(vp));
		for (int points : history)
			widest = Math.max(widest, total.getPaint().measureText(String.valueOf(points)));
		total.setMinWidth((int) Math.ceil(widest) + total.getCompoundPaddingLeft() + total.getCompoundPaddingRight());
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

	/** Opens the box with where the points come from, or closes it */
	void setOpen(boolean open) {
		this.open = open;
		pointsView.setVisibility(open ? VISIBLE : GONE);
		details.setText(summary + (open ? OPEN : CLOSED));
	}

	boolean isChosen() {
		return chosen;
	}

	/** The selected player gets the gold edge; the board shows their cards, see showOnBoard() */
	void setChosen(boolean chosen) {
		this.chosen = chosen;
		setActivated(chosen);
	}

	/** The board shows how many of each card this player has */
	void showOnBoard() {
		gt.setSupplySizes(cardCounts, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens, tokens, perPlayerTokens);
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
