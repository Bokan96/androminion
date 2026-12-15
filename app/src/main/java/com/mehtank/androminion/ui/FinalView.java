package com.mehtank.androminion.ui;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.View.OnClickListener;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ToggleButton;

import com.mehtank.androminion.R;

/**
 * Displays score etc upon end of game.
 *
 */
public class FinalView extends LinearLayout implements OnClickListener {
	private static final String TAG = "FinalView";
	
	private GameTable gt;
	private int[] cardCounts, embargos, pileVpTokens, pileDebtTokens, pileTradeRouteTokens;
	private int[][][] tokens;
	private int[][] perPlayerTokens;

	private final int vp, numTurns;
	public ToggleButton showCards;

	public FinalView(Context context, GameTable gt, String nameStr, int numTurns, int[] embargos, int[] pileVpTokens, int[] pileDebtTokens, int[] pileTradeRouteTokens, int[][][] tokens, int[][] perPlayerTokens, int numCards, int[] cardCounts, int vp, boolean winner) {
		super(context);
		setOrientation(HORIZONTAL);
		setGravity(Gravity.CENTER_VERTICAL);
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
		// The first line has the name and the points, the second one the turns and cards
		String[] lines = context.getString(R.string.final_view_text, nameStr, "" + vp, "" + numTurns, "" + numCards).split("\n", 2);
		name.setText(lines[0]);
		((TextView) findViewById(R.id.details)).setText(lines[1]);
		if (winner) {
			setActivated(true); // gold edge, see score_row.xml
			TypedValue accent = new TypedValue();
			context.getTheme().resolveAttribute(R.attr.accentColor, accent, true);
			name.setTextColor(accent.data);
		}
		
		showCards = (ToggleButton) findViewById(R.id.showCards);
        showCards.setOnClickListener(this);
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
