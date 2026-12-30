package com.mehtank.androminion.util;

import java.util.ArrayList;
import java.util.List;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;

import com.mehtank.androminion.ui.DeckView;
import com.mehtank.androminion.ui.GameTable;

public class PlayerAdapter extends ArrayAdapter<PlayerSummary> {
	private static final String TAG = "PlayerAdapter";
	
	private LinearLayout container = null;

	/** Is told about a tap on the row of a player */
	public interface OnRowClickListener {
		void onRowClick(int player);
	}

	private OnRowClickListener rowClickListener;

	public void setOnRowClickListener(OnRowClickListener listener) {
		rowClickListener = listener;
	}

	private ArrayList<View> deckStatusItems = new ArrayList<View>();
	
	
	public void setContainer(LinearLayout l) {
		container = l;
	}
	
	public View get(int p) {
		return deckStatusItems.get(p);
	}
	
	public PlayerAdapter(Context context) {
		super(context, 0);
	}
	
	public PlayerAdapter(Context context, List<PlayerSummary> players) {
		super(context, 0, players);
	}
	
	@Override
	public View getView(int pos, View origView, ViewGroup parent) {
		DeckView dv;
		PlayerSummary ps;
		if(origView == null) {
			dv = new DeckView(getContext());
			dv.setLongClickable(true);
			dv.setOnColumnsChange(this::alignRows);
		} else {
			dv = (DeckView) origView;
		}
		ps = getItem(pos);
		final int player = pos;
		SoundEffects.noPhoneSound(dv);
		dv.setOnClickListener(v -> {
			if (rowClickListener != null)
				rowClickListener.onRowClick(player);
		});
		dv.setRow(ps.isViewer);
		dv.setTint(GameTable.getPlayerColor(getContext().getResources(), pos));
		dv.set(ps.name, ps.turns, ps.deckSize, ps.stashOnDeck, ps.handSize, ps.stashesInHand, ps.numCards, ps.vp, ps.pt, ps.vt, ps.dt, ps.gct, ps.villagers, 
				ps.minusOneCoinTokenOn, ps.minusOneCardTokenOn, ps.journeyToken,
				ps.hasDeluded, ps.hasEnvious, ps.hasLostInTheWoods, ps.hasMiserable, ps.hasTwiceMiserable,
				ps.hasFlag, ps.hasHorn, ps.hasKey, ps.hasLantern, ps.hasTreasureChest,
				ps.highlight, ps.showColor, ps.color);
		return dv;
	}
	
	
	/** The names of all rows are equally wide, so that what comes after them is in line, and so are their numbers */
	private void alignRows() {
		int[] widest = new int[3];
		for (int i = 0; i < container.getChildCount(); i++) {
			int[] columns = ((DeckView) container.getChildAt(i)).getColumns();
			for (int j = 0; j < widest.length; j++)
				widest[j] = Math.max(widest[j], columns[j]);
		}
		for (int i = 0; i < container.getChildCount(); i++)
			((DeckView) container.getChildAt(i)).setColumns(widest);
	}

	@Override
	public void notifyDataSetChanged() {
		if (container == null) {
			return;
		}
		int numItems = this.getCount();
		int realChildCount = container.getChildCount();
		for (int i = 0; i < numItems; i++) {
			View child = null;
			if (realChildCount > i) {
				child = container.getChildAt(i);
			}
			if (child == null) {
				child = getView(i, null, container);
				container.addView(child, i);
			} else {
				getView(i, child, container);
			}
		}
		while (container.getChildCount() > numItems) {
			container.removeViewAt(numItems);
		}
		alignRows();
		
	}
}
