package com.mehtank.androminion.ui;

import java.util.ArrayList;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import com.mehtank.androminion.R;
import com.mehtank.androminion.activities.GameActivity;
import com.mehtank.androminion.util.CardGroup;
import com.vdom.comms.Event;
import com.vdom.comms.Event.EventObject;

/**
 * Lets the player drag cards into the order in which they go back on the deck.
 */
public class OrderCardsView extends BottomInputView {
	private static final String TAG = "OrderCardsView";

	private final CardGroup cardGroup;
	private final int[] cards; // card-IDs in the original order
	private final ArrayList<Integer> order = new ArrayList<Integer>(); // indices into cards[], top of the deck first

	public OrderCardsView(GameActivity top, String header, int[] cards) {
		super(top, header); // calls makeContentView
		this.cards = cards;
		for (int i = 0; i < cards.length; i++)
			order.add(i);

		cardGroup = new CardGroup(top, false);
		DragNDropListView list = (DragNDropListView) findViewById(R.id.orderList);
		list.setAdapter(cardGroup);
		list.setDropListener(new DragNDropListView.DragListener() {
			@Override
			public void onDrag(int from, int to) {
				order.add(to, order.remove(from));
				showOrder();
			}
		});
		findViewById(R.id.accept).setOnClickListener(new OnClickListener() {
			@Override public void onClick(View v) { accept(); }
		});
		showOrder();
	}

	private void showOrder() {
		int[] cs = new int[cards.length];
		for (int i = 0; i < cs.length; i++)
			cs[i] = cards[order.get(i)];
		GameTableViews.newCardGroup(cardGroup, cs);
	}

	/**
	 * 'accept' pressed: return cards in order and close view
	 */
	private void accept() {
		((FrameLayout) this.getParent()).removeView(this);
		int[] is = new int[order.size()];
		for (int i = 0; i < is.length; i++)
			is[i] = order.get(i);
		top.handle(new Event(Event.EType.CARDORDER).setObject(new EventObject(is)));
	}

	@Override
	protected View makeContentView(GameActivity activity) {
		return LayoutInflater.from(activity).inflate(R.layout.view_ordercards, this, false);
	}
}
