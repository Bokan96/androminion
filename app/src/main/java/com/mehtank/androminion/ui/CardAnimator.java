package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.Paint;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.Animation.AnimationListener;
import android.view.animation.AnimationSet;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.TranslateAnimation;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.vdom.comms.MyCard;

/**
 * Shows for a moment which card a player gained, trashed or revealed, as a small label next to the player's name.
 */
public class CardAnimator {
	private static final String TAG = "CardAnimator";

	public static enum ShowCardType {OBTAINED, TRASHED, REVEALED};

	private static final int MOVE_MILLIS = 1000;
	private static final int TOTAL_MILLIS = 2000;

	/** @param player the row of the player, see view_deck.xml */
	public void showCard(View player, MyCard card, ShowCardType type) {
		final ViewGroup rootView = (ViewGroup) player.getRootView();
		final TextView label = makeLabel(player.getContext(), card, type);
		int height = player.getHeight();

		// Start after the name, the status icons and the labels that are still showing
		int gap = dp(player.getContext(), 6);
		View name = player.findViewById(R.id.name);
		int[] row = new int[2];
		player.getLocationInWindow(row);
		int left = row[0] + name.getRight() + gap;
		ViewGroup icons = (ViewGroup) player.findViewById(R.id.statusIcons);
		for (int i = 0; i < icons.getChildCount(); i++) {
			if (icons.getChildAt(i).getVisibility() == View.VISIBLE)
				left = Math.max(left, row[0] + icons.getLeft() + icons.getChildAt(i).getRight() + gap);
		}
		int start = left;
		for (int i = 0; i < rootView.getChildCount(); i++) {
			View v = rootView.getChildAt(i);
			if (v.getTag() == this && ((FrameLayout.LayoutParams) v.getLayoutParams()).topMargin == row[1])
				left = Math.max(left, v.getRight() + gap);
		}
		label.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
		if (left + label.getMeasuredWidth() > row[0] + player.getWidth())
			left = start;

		FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, height, Gravity.TOP | Gravity.LEFT);
		lp.leftMargin = left;
		lp.topMargin = row[1];
		label.setTag(this);
		rootView.addView(label, lp);

		AnimationSet anims = new AnimationSet(true);
		anims.setInterpolator(new DecelerateInterpolator());
		if (type == ShowCardType.OBTAINED) {
			anims.addAnimation(new AlphaAnimation(0, 1));
			anims.addAnimation(new TranslateAnimation(0, 0, -height, 0));
		} else if (type == ShowCardType.TRASHED) {
			anims.addAnimation(new AlphaAnimation(1, 0.5f));
		} else {
			anims.addAnimation(new TranslateAnimation(-gap, 0, 0, 0));
		}
		for (Animation a : anims.getAnimations())
			a.setDuration(MOVE_MILLIS);
		Animation hold = new AlphaAnimation(1, 1);
		hold.setDuration(TOTAL_MILLIS);
		anims.addAnimation(hold);
		anims.setAnimationListener(new AnimationListener() {
			@Override
			public void onAnimationEnd(Animation animation) {
				label.setVisibility(View.GONE);
				// Views can't be removed while their animation is being drawn
				rootView.post(new Runnable() {
					@Override public void run() { rootView.removeView(label); }
				});
			}
			@Override public void onAnimationRepeat(Animation animation) {}
			@Override public void onAnimationStart(Animation animation) {}
		});
		label.startAnimation(anims);
	}

	private static TextView makeLabel(Context context, MyCard card, ShowCardType type) {
		TextView label = new TextView(context);
		label.setTextAppearance(context, R.style.style_cardview_name);
		label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
		label.setIncludeFontPadding(false);
		label.setSingleLine();
		label.setGravity(Gravity.CENTER_VERTICAL);
		label.setPadding(dp(context, 11), 0, dp(context, 8), 0);
		label.setText(card.name);
		if (type == ShowCardType.TRASHED)
			label.setPaintFlags(label.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
		TileDrawable tile = new TileDrawable(context.getResources().getDisplayMetrics().density);
		CardView.setTileColors(context, tile, card);
		label.setBackground(tile);
		return label;
	}

	private static int dp(Context context, int dp) {
		return Math.round(dp * context.getResources().getDisplayMetrics().density);
	}
}
