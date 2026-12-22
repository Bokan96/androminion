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
import android.view.View.OnClickListener;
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
public class FinalView extends LinearLayout implements OnClickListener {
	private static final String TAG = "FinalView";
	private static final String CLOSED = "  \u25be", OPEN = "  \u25b4";
	
	private GameTable gt;
	private int[] cardCounts, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens;
	private int[][][] tokens;
	private int[][] perPlayerTokens;

	private final int vp, numTurns;
	public ToggleButton showCards;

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

		LayoutInflater.from(context).inflate(R.layout.view_final, this, true);
		TextView name = (TextView) findViewById(R.id.name);
		// The name and the points, below them the turns and cards, each in the form its number needs
		Resources resources = context.getResources();
		name.setText(resources.getQuantityString(R.plurals.final_points, vp, nameStr, vp));
		final TextView details = (TextView) findViewById(R.id.details);
		final String summary = context.getString(R.string.final_details,
				resources.getQuantityString(R.plurals.final_turns, numTurns, numTurns),
				resources.getQuantityString(R.plurals.final_cards, numCards, numCards));
		final ViewGroup pointsView = (ViewGroup) findViewById(R.id.points);
		boolean pictures = CardView.hasPictures(context);
		for (Strings.Points p : points)
			addPoints(pointsView, p, pictures);
		details.setText(summary + CLOSED);
		setOnClickListener(v -> {
			boolean open = pointsView.getVisibility() != VISIBLE;
			pointsView.setVisibility(open ? VISIBLE : GONE);
			details.setText(summary + (open ? OPEN : CLOSED));
			gt.fitScores();
		});
		if (winner) {
			setActivated(true); // gold edge, see score_row.xml
			TypedValue accent = new TypedValue();
			context.getTheme().resolveAttribute(R.attr.accentColor, accent, true);
			name.setTextColor(accent.data);
		}
		
		showCards = (ToggleButton) findViewById(R.id.showCards);
        showCards.setOnClickListener(this);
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

	@Override
	public void onClick(View v) {
		if (showCards.isChecked()) {
			gt.uncheckAllShowCardsButtons();
			gt.setSupplySizes(cardCounts, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens, tokens, perPlayerTokens);
			showCards.setChecked(true);
		} else
			gt.uncheckAllShowCardsButtons();
	}
}
