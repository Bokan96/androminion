package com.mehtank.androminion.ui;

import java.util.List;

import android.content.Context;
import android.content.res.Resources;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.View.OnClickListener;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ToggleButton;

import com.mehtank.androminion.R;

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

	public FinalView(Context context, GameTable gt, String nameStr, int numTurns, int[] embargos, int[] pileVpTokens, int[] pileDebtTokens, int[] pileTradeRouteTokens, int[][][] tokens, int[][] perPlayerTokens, int numCards, int[] cardCounts, int vp, boolean winner, List<String[]> points) {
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
		for (String[] p : points)
			addPoints(pointsView, p[0], p[1]);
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

	private void addPoints(ViewGroup parent, String source, String points) {
		View row = LayoutInflater.from(getContext()).inflate(R.layout.view_final_points, parent, false);
		((TextView) row.findViewById(R.id.source)).setText(source);
		((TextView) row.findViewById(R.id.count)).setText(points);
		parent.addView(row);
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
