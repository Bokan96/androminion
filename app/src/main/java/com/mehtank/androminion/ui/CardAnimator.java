package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.Paint;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.View.MeasureSpec;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.TranslateAnimation;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.mehtank.androminion.R;
import com.vdom.comms.MyCard;

/**
 * Shows which cards a player gained, trashed or revealed, as small labels next to the player's name.
 * Gained cards stay there until the next turn of that player, so that nobody has to look them up in the log.
 */
public class CardAnimator {
	private static final String TAG = "CardAnimator";

	public static enum ShowCardType {OBTAINED, TRASHED, REVEALED};

	private static final int FADE_MILLIS = 1000;
	private static final int SHOW_MILLIS = 2000;

	/** A gained card, and how many of them in a row */
	private static class Gained {
		final String name;
		int count = 1;

		Gained(String name) {
			this.name = name;
		}
	}

	/**
	 * @param player the row of the player, see view_deck.xml
	 * @param isOld whether it happened before the game was interrupted. Then it is shown without animation.
	 */
	public void showCard(View player, MyCard card, ShowCardType type, boolean isOld) {
		if (player == null)
			return;
		final LinearLayout labels = (LinearLayout) player.findViewById(R.id.labels);
		TextView last = (TextView) labels.getChildAt(labels.getChildCount() - 1);
		final TextView label;
		if (type == ShowCardType.OBTAINED && last != null && last.getTag() != null
				&& ((Gained) last.getTag()).name.equals(card.name)) {
			Gained gained = (Gained) last.getTag();
			gained.count++;
			label = last;
			label.setText(card.name + " \u00d7" + gained.count);
		} else {
			label = makeLabel(player.getContext(), card, type);
			LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
			lp.rightMargin = dp(player.getContext(), 4);
			labels.addView(label, lp);
		}
		removeOldLabels(player, labels);
		if (isOld)
			return;

		AnimationSet anims = new AnimationSet(true);
		anims.setInterpolator(new DecelerateInterpolator());
		if (type == ShowCardType.TRASHED) {
			anims.addAnimation(new AlphaAnimation(1, 0.5f));
		} else {
			anims.addAnimation(new AlphaAnimation(0, 1));
			anims.addAnimation(new TranslateAnimation(0, 0, -player.getHeight(), 0));
		}
		for (Animation a : anims.getAnimations())
			a.setDuration(FADE_MILLIS);
		anims.setFillAfter(type == ShowCardType.TRASHED);
		label.startAnimation(anims);

		if (type != ShowCardType.OBTAINED) {
			label.postDelayed(new Runnable() {
				@Override public void run() {
					label.clearAnimation();
					labels.removeView(label);
				}
			}, SHOW_MILLIS);
		}
	}

	/** Removes the labels of a player, because a new turn starts. */
	public void clear(View player) {
		ViewGroup labels = player == null ? null : (ViewGroup) player.findViewById(R.id.labels);
		if (labels != null)
			labels.removeAllViews();
	}

	/** Removes the oldest labels until the others fit between the name and the numbers of the player. */
	private static void removeOldLabels(View player, LinearLayout labels) {
		int room = player.findViewById(R.id.counts).getLeft() - player.findViewById(R.id.statusIcons).getLeft() - labels.getLeft();
		if (room <= 0)
			return; // not laid out yet
		while (labels.getChildCount() > 1) {
			labels.measure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
			if (labels.getMeasuredWidth() <= room)
				break;
			labels.removeViewAt(0);
		}
		labels.requestLayout();
	}

	private static TextView makeLabel(Context context, MyCard card, ShowCardType type) {
		TextView label = new TextView(context);
		label.setTextAppearance(context, R.style.style_cardview_name);
		label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
		label.setIncludeFontPadding(false);
		label.setSingleLine();
		label.setGravity(Gravity.CENTER_VERTICAL);
		label.setPadding(dp(context, 10), dp(context, 1), dp(context, 7), dp(context, 1));
		label.setText(card.name);
		if (type == ShowCardType.OBTAINED)
			label.setTag(new Gained(card.name));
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
