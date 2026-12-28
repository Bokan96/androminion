package com.mehtank.androminion.ui;

import java.util.HashMap;
import java.util.Map;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.View.MeasureSpec;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.mehtank.androminion.R;
import com.vdom.comms.MyCard;

/**
 * Shows which cards a player gained or revealed, or where a card went, as small labels next to the player's name. The
 * icon in front of the card says what happened to it.
 * Gained cards stay there until the next turn of that player, so that nobody has to look them up in the log. The others
 * go after a while.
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

	/** How long a label takes to come in from the right, and to its new place when others have come or gone */
	private static final long ENTER_MS = 320, SHIFT_MS = 220, LEAVE_MS = 200;
	/** Labels come one after another, in all rows together, but none waits longer than the second number */
	private static final long NEXT_MS = 260, LONGEST_WAIT_MS = 1000;
	/** How long a label is there at least, unless there is no space, and how long the edge of a new one is gold */
	private static final long SHOW_MS = 6000, NEW_MS = 1400;
	private static final int ENTER_DP = 36, GAP_DP = 3;
	private static final float AGAIN_SCALE = 1.15f;

	/** When the last label comes in: the next one waits for it */
	private long lastEnters;

	/** What a label says, and how many of the card in a row */
	private static class Shown {
		final String name;
		final ShowCardType type;
		final TileDrawable tile;
		int count = 1;
		long entered;
		/** Takes the label away again, if it is there only for a while */
		Runnable remove;
		Runnable noLongerNew;

		Shown(String name, ShowCardType type, TileDrawable tile) {
			this.name = name;
			this.type = type;
			this.tile = tile;
		}
	}

	/**
	 * The labels of a row are in the order in which things happened, with an arrow from each to the next. A new one
	 * comes in from the right, after those before it.
	 * @param player the row of the player, see view_deck.xml
	 * @param isOld whether it happened before the game was interrupted. Then it is shown without animation.
	 */
	public void showCard(View player, MyCard card, ShowCardType type, boolean isOld) {
		if (player == null)
			return;
		final LinearLayout labels = (LinearLayout) player.findViewById(R.id.labels);
		TextView last = getLast(labels, type);
		final boolean again = last != null && ((Shown) last.getTag()).name.equals(card.name);
		final TextView label = again ? last : makeLabel(player.getContext(), card, type);
		final Shown shown = (Shown) label.getTag();
		change(labels, () -> {
			if (again) {
				label.setText(card.name + " \u00d7" + ++shown.count);
				labels.removeView(label); // to the end, where it stays in sight
			}
			LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
			lp.rightMargin = dp(player.getContext(), GAP_DP);
			labels.addView(label, lp);
		}, !isOld);
		label.removeCallbacks(shown.remove);
		label.removeCallbacks(shown.noLongerNew);
		if (isOld)
			return;

		long now = SystemClock.uptimeMillis();
		long wait = 0;
		if (again) {
			// It is there already, or on its way or about to go: it only gets a bit larger for a moment
			label.animate().cancel();
			label.setTranslationY(0);
			label.setScaleX(AGAIN_SCALE);
			label.setScaleY(AGAIN_SCALE);
			label.animate().scaleX(1).scaleY(1).alpha(1).translationX(0).setStartDelay(0).setDuration(ENTER_MS).setInterpolator(new DecelerateInterpolator()).start();
		} else {
			wait = Math.max(0, Math.min(LONGEST_WAIT_MS, lastEnters + NEXT_MS - now));
			lastEnters = now + wait;
			label.setAlpha(0);
			label.setTranslationX(dp(player.getContext(), ENTER_DP));
			label.animate().alpha(1).translationX(0).setStartDelay(wait).setDuration(ENTER_MS).setInterpolator(new DecelerateInterpolator()).start();
		}
		shown.entered = now + wait;
		shown.tile.setBorder(CardView.getThemeColor(player.getContext(), R.attr.accentColor), 1.5f);
		shown.noLongerNew = () -> shown.tile.setBorder(CardView.getThemeColor(player.getContext(), R.attr.tileBorderColor), 1);
		label.postDelayed(shown.noLongerNew, wait + NEW_MS);

		if (type != ShowCardType.OBTAINED) {
			shown.remove = () -> leave(labels, label);
			label.postDelayed(shown.remove, wait + SHOW_MS);
		}
	}

	/** A new turn of the player starts: the labels of the last one go, but nobody could read one that has only just come */
	public void newTurn(View player) {
		LinearLayout labels = player == null ? null : (LinearLayout) player.findViewById(R.id.labels);
		for (int i = 0; labels != null && i < labels.getChildCount(); i++) {
			View label = labels.getChildAt(i);
			Shown shown = (Shown) label.getTag();
			if (shown.type != ShowCardType.OBTAINED)
				continue; // goes on its own
			label.removeCallbacks(shown.remove);
			shown.remove = () -> leave(labels, label);
			label.postDelayed(shown.remove, Math.max(0, shown.entered + SHOW_MS - SystemClock.uptimeMillis()));
		}
	}

	/** Removes the labels of a player at once, for another game */
	public void clear(View player) {
		ViewGroup labels = player == null ? null : (ViewGroup) player.findViewById(R.id.labels);
		if (labels != null)
			labels.removeAllViews();
	}

	private static void leave(LinearLayout labels, View label) {
		label.animate().alpha(0).translationY(-label.getHeight() / 2f).setStartDelay(0).setDuration(LEAVE_MS).withEndAction(() -> {
			if (label.getParent() == labels) // not if another game has started
				change(labels, () -> labels.removeView(label), true);
		}).start();
	}

	/** @return the last label of a player that can be seen, which is the newest one, or null */
	static View getNewest(ViewGroup labels) {
		for (int i = labels.getChildCount() - 1; i >= 0; i--) {
			if (labels.getChildAt(i).getVisibility() == View.VISIBLE)
				return labels.getChildAt(i);
		}
		return null;
	}

	private static TextView getLast(LinearLayout labels, ShowCardType type) {
		for (int i = labels.getChildCount() - 1; i >= 0; i--) {
			if (((Shown) labels.getChildAt(i).getTag()).type == type)
				return (TextView) labels.getChildAt(i);
		}
		return null;
	}

	/** Adds or removes labels, and the others move to their new places. */
	private static void change(LinearLayout labels, Runnable change, boolean animate) {
		Map<View, Float> before = new HashMap<View, Float>();
		for (int i = 0; i < labels.getChildCount(); i++) {
			View label = labels.getChildAt(i);
			if (label.getVisibility() == View.VISIBLE && label.getWidth() > 0)
				before.put(label, label.getX());
		}
		change.run();
		hideOldLabels(labels);
		if (!animate || before.isEmpty() || !labels.isShown() || !CardView.animationsOn(labels.getContext()))
			return;
		labels.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
			@Override
			public boolean onPreDraw() {
				labels.getViewTreeObserver().removeOnPreDrawListener(this);
				for (Map.Entry<View, Float> entry : before.entrySet()) {
					View label = entry.getKey();
					if (label.getParent() != labels || label.getVisibility() != View.VISIBLE || Math.abs(label.getX() - entry.getValue()) < 1)
						continue;
					label.setX(entry.getValue());
					label.animate().translationX(0).setStartDelay(0).setDuration(SHIFT_MS).setInterpolator(new DecelerateInterpolator()).start();
				}
				return true;
			}
		});
	}

	/**
	 * Hides the oldest labels until the others fit between the name and the tokens of the player. Those of gained cards
	 * are back when the labels that are there only for a while have gone.
	 */
	static void hideOldLabels(LinearLayout labels) {
		int first = 0;
		for (int i = 0; i < labels.getChildCount(); i++) {
			TextView label = (TextView) labels.getChildAt(i);
			label.setVisibility(View.VISIBLE);
			if (labels.getWidth() > 0 && label.getMaxWidth() != labels.getWidth())
				label.setMaxWidth(labels.getWidth()); // a single long name gets shorter
			setFirst(label, i == 0);
		}
		while (labels.getWidth() > 0 && first < labels.getChildCount() - 1) {
			labels.measure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
			if (labels.getMeasuredWidth() <= labels.getWidth())
				break;
			labels.getChildAt(first++).setVisibility(View.GONE);
			setFirst((TextView) labels.getChildAt(first), true);
		}
		labels.requestLayout();
	}

	/** The first label that can be seen has no arrow in front of it */
	private static void setFirst(TextView label, boolean first) {
		Context context = label.getContext();
		int arrow = first ? 0 : dp(context, ARROW_DP);
		if (label.getBackground() instanceof LabelDrawable && ((LabelDrawable) label.getBackground()).arrow == arrow)
			return;
		label.setBackground(new LabelDrawable(((Shown) label.getTag()).tile, arrow, CardView.getThemeColor(context, R.attr.tableTextColor),
				context.getResources().getDisplayMetrics().density));
		label.setPadding(arrow + dp(context, 9), dp(context, 1), dp(context, 7), dp(context, 1));
	}

	private static final int ARROW_DP = 9;

	/** The tile of a label, with an arrow on its left that comes from the label before it */
	private static class LabelDrawable extends InsetDrawable {
		final int arrow;
		private final float density;
		private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final Path path = new Path();

		LabelDrawable(TileDrawable tile, int arrow, int color, float density) {
			super(tile, arrow, 0, 0, 0);
			this.arrow = arrow;
			this.density = density;
			paint.setColor(color);
			paint.setAlpha(0xB0);
			paint.setStyle(Paint.Style.STROKE);
			paint.setStrokeWidth(1.6f * density);
			paint.setStrokeCap(Paint.Cap.ROUND);
			paint.setStrokeJoin(Paint.Join.ROUND);
		}

		@Override
		public void draw(Canvas canvas) {
			super.draw(canvas);
			if (arrow == 0)
				return;
			float left = getBounds().left + 1.2f * density, middle = getBounds().exactCenterY(), size = 3.2f * density;
			path.reset();
			path.moveTo(left, middle - size);
			path.lineTo(left + size, middle);
			path.lineTo(left, middle + size);
			canvas.drawPath(path, paint);
		}
	}

	private static TextView makeLabel(Context context, MyCard card, ShowCardType type) {
		TextView label = new TextView(context);
		label.setTextAppearance(context, R.style.style_cardview_name);
		label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
		label.setIncludeFontPadding(false);
		label.setSingleLine();
		label.setEllipsize(TextUtils.TruncateAt.END);
		label.setGravity(Gravity.CENTER_VERTICAL);
		label.setText(card.name);
		TileDrawable tile = new TileDrawable(context.getResources().getDisplayMetrics().density);
		CardView.setTileColors(context, tile, card);
		label.setTag(new Shown(card.name, type, tile));
		if (type.icon != 0) {
			Drawable icon = ContextCompat.getDrawable(context, type.icon).mutate();
			icon.setTint(label.getCurrentTextColor());
			icon.setBounds(0, 0, dp(context, ICON_DP), dp(context, ICON_DP));
			label.setCompoundDrawables(icon, null, null, null);
			label.setCompoundDrawablePadding(dp(context, 4));
		}
		setFirst(label, true);
		return label;
	}

	private static int dp(Context context, int dp) {
		return Math.round(dp * context.getResources().getDisplayMetrics().density);
	}
}
