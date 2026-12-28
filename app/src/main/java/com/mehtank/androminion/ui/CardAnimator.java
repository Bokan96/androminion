package com.mehtank.androminion.ui;

import android.content.Context;
import android.graphics.drawable.Drawable;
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

import androidx.core.content.ContextCompat;

import com.mehtank.androminion.R;
import com.vdom.comms.MyCard;

/**
 * Shows which cards a player gained or revealed, or where a card went, as small labels next to the player's name. The
 * icon in front of the card says what happened to it.
 * Gained cards stay there until the next turn of that player, so that nobody has to look them up in the log.
 */
public class CardAnimator {
	private static final String TAG = "CardAnimator";

	public static enum ShowCardType {
		OBTAINED(R.drawable.ic_label_gained),
		/** Has no label: the card itself is shown, see CardNotice */
		TRASHED(0),
		REVEALED(R.drawable.ic_label_revealed),
		ON_DECK(R.drawable.ic_label_on_deck),
		/** Also exiled, or put onto a mat */
		SET_ASIDE(R.drawable.ic_label_set_aside),
		/** To another player */
		PASSED(R.drawable.ic_label_passed);

		final int icon;

		ShowCardType(int icon) {
			this.icon = icon;
		}
	}

	private static final int ICON_DP = 11;

	private static final int FADE_MILLIS = 1000;
	private static final int SHOW_MILLIS = 2000;

	/** What a label says, and how many of the card in a row */
	private static class Shown {
		final String name;
		final ShowCardType type;
		int count = 1;
		/** Takes the label away again, if it is there only for a moment */
		Runnable remove;

		Shown(String name, ShowCardType type) {
			this.name = name;
			this.type = type;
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
		TextView last = getLast(labels, type);
		final TextView label;
		if (last != null && ((Shown) last.getTag()).name.equals(card.name)) {
			label = last;
			label.setText(card.name + " \u00d7" + ++((Shown) label.getTag()).count);
			label.clearAnimation();
			labels.removeView(label); // to the end, where it stays in sight
		} else {
			label = makeLabel(player.getContext(), card, type);
		}
		final Shown shown = (Shown) label.getTag();
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		lp.rightMargin = dp(player.getContext(), 4);
		labels.addView(label, lp);
		hideOldLabels(player, labels);
		if (isOld)
			return;

		AnimationSet anims = new AnimationSet(true);
		anims.setInterpolator(new DecelerateInterpolator());
		anims.addAnimation(new AlphaAnimation(0, 1));
		anims.addAnimation(new TranslateAnimation(0, 0, -player.getHeight(), 0));
		for (Animation a : anims.getAnimations())
			a.setDuration(FADE_MILLIS);
		label.startAnimation(anims);

		if (type != ShowCardType.OBTAINED) {
			label.removeCallbacks(shown.remove);
			shown.remove = () -> {
				label.clearAnimation();
				if (label.getParent() == labels) { // not if a new turn has started
					labels.removeView(label);
					hideOldLabels(player, labels);
				}
			};
			label.postDelayed(shown.remove, SHOW_MILLIS);
		}
	}

	/** Removes the labels of a player, because a new turn starts. */
	public void clear(View player) {
		ViewGroup labels = player == null ? null : (ViewGroup) player.findViewById(R.id.labels);
		if (labels != null)
			labels.removeAllViews();
	}

	private static TextView getLast(LinearLayout labels, ShowCardType type) {
		for (int i = labels.getChildCount() - 1; i >= 0; i--) {
			if (((Shown) labels.getChildAt(i).getTag()).type == type)
				return (TextView) labels.getChildAt(i);
		}
		return null;
	}

	/**
	 * Hides the oldest labels until the others fit between the name and the numbers of the player. Those of gained cards
	 * are back when the labels that are there only for a moment have gone.
	 */
	private static void hideOldLabels(View player, LinearLayout labels) {
		int room = player.findViewById(R.id.counts).getLeft() - player.findViewById(R.id.statusIcons).getLeft() - labels.getLeft();
		if (room <= 0)
			return; // not laid out yet
		for (int i = 0; i < labels.getChildCount(); i++)
			labels.getChildAt(i).setVisibility(View.VISIBLE);
		for (int i = 0; i < labels.getChildCount() - 1; i++) {
			labels.measure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
			if (labels.getMeasuredWidth() <= room)
				break;
			labels.getChildAt(i).clearAnimation(); // it would be drawn until its end
			labels.getChildAt(i).setVisibility(View.GONE);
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
		label.setPadding(dp(context, 9), dp(context, 1), dp(context, 7), dp(context, 1));
		label.setText(card.name);
		label.setTag(new Shown(card.name, type));
		if (type.icon != 0) {
			Drawable icon = ContextCompat.getDrawable(context, type.icon).mutate();
			icon.setTint(label.getCurrentTextColor());
			icon.setBounds(0, 0, dp(context, ICON_DP), dp(context, ICON_DP));
			label.setCompoundDrawables(icon, null, null, null);
			label.setCompoundDrawablePadding(dp(context, 4));
		}
		TileDrawable tile = new TileDrawable(context.getResources().getDisplayMetrics().density);
		CardView.setTileColors(context, tile, card);
		label.setBackground(tile);
		return label;
	}

	private static int dp(Context context, int dp) {
		return Math.round(dp * context.getResources().getDisplayMetrics().density);
	}
}
