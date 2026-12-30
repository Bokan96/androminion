package com.mehtank.androminion.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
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
import com.mehtank.androminion.util.CardGroup;
import com.mehtank.androminion.util.SoundEffects;
import com.vdom.comms.MyCard;

/**
 * Shows which cards a player gained, trashed or revealed, or where a card went, as small labels next to the player's name. The
 * icon in front of the card says what happened to it, and a tap on the label shows the card.
 * The labels stay until the end of that player's next turn, so that nobody has to look them up in the log. A line
 * separates those of different turns, and those of earlier turns are paler. When the same thing happens again, the label
 * counts it, also in the turns of the others, but not from one turn of the player to the next: the first one goes sooner.
 */
public class CardAnimator {
	private static final String TAG = "CardAnimator";

	public static enum ShowCardType {
		OBTAINED(R.drawable.ic_label_gained),
		/** The card itself is shown, too, see CardNotice */
		TRASHED(R.drawable.ic_label_trashed),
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
	/** How long the edge of a new label is gold */
	private static final long NEW_MS = 1400;
	private static final int ENTER_DP = 36, GAP_DP = 3;
	private static final float AGAIN_SCALE = 1.15f, OLD_ALPHA = 0.6f;

	/** When the last label comes in: the next one waits for it */
	private long lastEnters;
	/** Counts the turns of all players */
	private int turn;

	/** What a label says, and how many times in a row it happened */
	private static class Shown {
		final String name;
		final ShowCardType type;
		final TileDrawable tile;
		/** How many turns the player of this row had begun by then */
		final int ownTurn;
		/** The turn of the game in which it happened, the last time */
		int turn;
		int count;
		/** The cards of the hands, the newest one first, if it was a whole hand */
		final List<int[]> hands = new ArrayList<int[]>();
		boolean old, leaves;
		Runnable noLongerNew;

		Shown(String name, ShowCardType type, TileDrawable tile, int ownTurn) {
			this.name = name;
			this.type = type;
			this.tile = tile;
			this.ownTurn = ownTurn;
		}
	}

	/** After a tap on the label for a revealed hand */
	public interface HandsListener {
		/** @param hands the newest one first */
		void show(List<int[]> hands);
	}

	/**
	 * The labels of a row are in the order in which things happened, with a line between two turns. A new one comes in from the right, after those before it.
	 * @param player the row of the player, see view_deck.xml
	 * @param isOld whether it happened before the game was interrupted. Then it is shown without animation.
	 */
	public void showCard(View player, MyCard card, ShowCardType type, boolean isOld) {
		show(player, card.name, card, type, isOld, null, label -> {
			CardGroup group = new CardGroup(player.getContext(), false);
			new CardView(player.getContext(), group, card).showDetails(false);
		});
	}

	/** A single label for all cards that a player reveals together; a tap on it shows them, and those of the hands before it */
	public void showRevealed(View player, String text, int[] hand, HandsListener onTap) {
		show(player, text, null, ShowCardType.REVEALED, false, hand, label -> {
			onTap.show(((Shown) label.getTag()).hands);
		});
	}

	/**
	 * @param card for the colours of the label, or null
	 * @param hand the cards of a whole hand, or null
	 */
	private void show(View player, String name, MyCard card, ShowCardType type, boolean isOld, int[] hand, View.OnClickListener onTap) {
		if (player == null)
			return;
		final LinearLayout labels = (LinearLayout) player.findViewById(R.id.labels);
		TextView same = getSame(labels, name, type);
		final boolean again = same != null;
		final TextView label = again ? same : makeLabel(player.getContext(), name, card, type, getOwnTurn(labels));
		final Shown shown = (Shown) label.getTag();
		shown.turn = turn;
		shown.count++;
		if (hand != null)
			shown.hands.add(0, hand);
		if (!again) {
			SoundEffects.noPhoneSound(label);
			label.setOnClickListener(onTap);
			label.setOnLongClickListener(v -> player.performLongClick());
		} else if (shown.old) { // it belongs to this turn now
			shown.old = false;
			if (isOld)
				label.setAlpha(1);
		}
		change(labels, () -> {
			if (again) {
				label.setText(name + " \u00d7" + shown.count);
				labels.removeView(label); // to the end, where it stays in sight
			}
			// As high as the row, so that it is easy to tap
			LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT);
			lp.rightMargin = dp(player.getContext(), GAP_DP);
			labels.addView(label, lp);
		}, !isOld);
		makeOldPaler(labels, !isOld);
		label.removeCallbacks(shown.noLongerNew);
		if (isOld)
			return;

		long now = SystemClock.uptimeMillis();
		long wait = 0;
		if (again) {
			// It is there already, or on its way: it only gets a bit larger for a moment
			label.animate().cancel();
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
		shown.tile.setBorder(CardView.getThemeColor(player.getContext(), R.attr.accentColor), 1.5f);
		shown.noLongerNew = () -> shown.tile.setBorder(CardView.getThemeColor(player.getContext(), R.attr.tileBorderColor), 1);
		label.postDelayed(shown.noLongerNew, wait + NEW_MS);
	}

	/**
	 * A new turn starts. The labels that a player got before their last turn go when that turn is over.
	 * @param rows the rows of all players
	 * @param isOld whether it happened before the game was interrupted
	 */
	public void newTurn(ViewGroup rows, int player, boolean isOld) {
		turn++;
		for (int i = 0; i < rows.getChildCount(); i++) {
			LinearLayout labels = (LinearLayout) rows.getChildAt(i).findViewById(R.id.labels);
			if (i == player)
				labels.setTag(getOwnTurn(labels) + 1);
			// With an extra turn, the last one is over, too
			int oldest = getOwnTurn(labels) - (i == player ? 1 : 0);
			for (int j = labels.getChildCount() - 1; j >= 0; j--) {
				TextView label = (TextView) labels.getChildAt(j);
				if (((Shown) label.getTag()).ownTurn >= oldest)
					continue;
				if (isOld)
					labels.removeViewAt(j);
				else
					leave(labels, label);
			}
			hideOldLabels(labels);
			makeOldPaler(labels, !isOld);
		}
	}

	private static int getOwnTurn(View labels) {
		return labels.getTag() == null ? 0 : (Integer) labels.getTag();
	}

	/** Removes the labels of a player at once, for another game */
	public void clear(View player) {
		ViewGroup labels = player == null ? null : (ViewGroup) player.findViewById(R.id.labels);
		if (labels == null)
			return;
		labels.removeAllViews();
		labels.setTag(null);
	}

	/** The labels of earlier turns are paler as soon as the player has a new turn, or a label of a newer one */
	private static void makeOldPaler(LinearLayout labels, boolean animate) {
		int newest = -1;
		for (int i = labels.getChildCount() - 1; i >= 0; i--) {
			View label = labels.getChildAt(i);
			Shown shown = (Shown) label.getTag();
			newest = Math.max(newest, shown.turn);
			if (shown.old || shown.leaves || shown.turn == newest && shown.ownTurn == getOwnTurn(labels))
				continue;
			shown.old = true;
			if (animate)
				label.animate().alpha(OLD_ALPHA).setStartDelay(0).setDuration(ENTER_MS).start();
			else
				label.setAlpha(OLD_ALPHA);
		}
	}

	private static void leave(LinearLayout labels, View label) {
		if (((Shown) label.getTag()).leaves)
			return;
		((Shown) label.getTag()).leaves = true;
		if (label.getVisibility() != View.VISIBLE) {
			labels.removeView(label);
			return;
		}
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

	/**
	 * @return the label that says the same, if it is the newest one, or in this turn the newest one for this kind of event:
	 *         the player can reveal and discard in turns, for example. Otherwise null.
	 */
	private TextView getSame(LinearLayout labels, String name, ShowCardType type) {
		for (int i = labels.getChildCount() - 1; i >= 0; i--) {
			TextView label = (TextView) labels.getChildAt(i);
			Shown shown = (Shown) label.getTag();
			if (shown.leaves || shown.ownTurn != getOwnTurn(labels))
				return null; // so are all before it
			if (shown.type == type)
				return shown.name.equals(name) && (shown.turn == turn || i == labels.getChildCount() - 1) ? label : null;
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
	 * Hides the oldest labels until the others fit between the name and the tokens of the player. They are back when there
	 * is space again.
	 */
	static void hideOldLabels(LinearLayout labels) {
		int first = 0;
		for (int i = 0; i < labels.getChildCount(); i++) {
			TextView label = (TextView) labels.getChildAt(i);
			label.setVisibility(View.VISIBLE);
			if (labels.getWidth() > 0 && label.getMaxWidth() != labels.getWidth())
				label.setMaxWidth(labels.getWidth()); // a single long name gets shorter
			setLead(label, i == 0 ? Lead.NONE : getTurn(labels.getChildAt(i - 1)) == getTurn(label) ? Lead.NONE : Lead.LINE);
		}
		while (labels.getWidth() > 0 && first < labels.getChildCount() - 1) {
			labels.measure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
			if (labels.getMeasuredWidth() <= labels.getWidth())
				break;
			labels.getChildAt(first++).setVisibility(View.GONE);
			setLead((TextView) labels.getChildAt(first), Lead.NONE);
		}
		labels.requestLayout();
	}

	private static int getTurn(View label) {
		return ((Shown) label.getTag()).turn;
	}

	/** What is in front of a label: nothing, or a line if the one before it is from another turn */
	private enum Lead { NONE, LINE }

	private static void setLead(TextView label, Lead lead) {
		Context context = label.getContext();
		if (label.getBackground() instanceof LabelDrawable && ((LabelDrawable) label.getBackground()).lead == lead)
			return;
		int width = lead == Lead.NONE ? 0 : dp(context, LEAD_DP);
		label.setBackground(new LabelDrawable(((Shown) label.getTag()).tile, lead, width, CardView.getThemeColor(context, R.attr.tableTextColor),
				Math.round(label.getPaint().getFontSpacing()) + 2 * dp(context, 1), context.getResources().getDisplayMetrics().density));
		label.setPadding(width + dp(context, 9), 0, dp(context, 7), 0);
	}

	private static final int LEAD_DP = 9;

	/** The tile of a label, in the middle of the height of the row, with or without a line on its left */
	private static class LabelDrawable extends InsetDrawable {
		final Lead lead;
		private final TileDrawable tile;
		private final int width, height;
		private final float density;
		private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

		/**
		 * @param width the space for the line
		 * @param height of the tile
		 */
		LabelDrawable(TileDrawable tile, Lead lead, int width, int color, int height, float density) {
			super(tile, width, 0, 0, 0);
			this.tile = tile;
			this.lead = lead;
			this.width = width;
			this.height = height;
			this.density = density;
			paint.setColor(color);
			paint.setStyle(Paint.Style.STROKE);
			paint.setStrokeWidth(1.6f * density);
			paint.setStrokeCap(Paint.Cap.ROUND);
		}

		@Override
		protected void onBoundsChange(Rect bounds) {
			super.onBoundsChange(bounds);
			if (tile == null)
				return; // still in the constructor
			int above = Math.max(0, (bounds.height() - height) / 2);
			tile.setBounds(bounds.left + width, bounds.top + above, bounds.right, bounds.bottom - above);
		}

		@Override
		public void draw(Canvas canvas) {
			super.draw(canvas);
			if (lead == Lead.NONE)
				return;
			float x = getBounds().left + 2.6f * density, middle = getBounds().exactCenterY();
			canvas.drawLine(x, middle - height / 2f, x, middle + height / 2f, paint);
		}
	}

	private static TextView makeLabel(Context context, String name, MyCard card, ShowCardType type, int ownTurn) {
		TextView label = new TextView(context);
		label.setTextAppearance(context, R.style.style_cardview_name);
		label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
		label.setIncludeFontPadding(false);
		label.setSingleLine();
		label.setEllipsize(TextUtils.TruncateAt.END);
		label.setGravity(Gravity.CENTER_VERTICAL);
		label.setText(name);
		TileDrawable tile = new TileDrawable(context.getResources().getDisplayMetrics().density);
		if (card != null) {
			CardView.setTileColors(context, tile, card);
		} else {
			int color = CardView.getThemeColor(context, R.attr.tileColor);
			tile.setStripe(false);
			tile.setCard(color, color, color);
			tile.setBorder(CardView.getThemeColor(context, R.attr.tileBorderColor), 1);
		}
		label.setTag(new Shown(name, type, tile, ownTurn));
		if (type.icon != 0) {
			Drawable icon = ContextCompat.getDrawable(context, type.icon).mutate();
			icon.setTint(label.getCurrentTextColor());
			icon.setBounds(0, 0, dp(context, ICON_DP), dp(context, ICON_DP));
			label.setCompoundDrawables(icon, null, null, null);
			label.setCompoundDrawablePadding(dp(context, 4));
		}
		setLead(label, Lead.NONE);
		return label;
	}

	private static int dp(Context context, int dp) {
		return Math.round(dp * context.getResources().getDisplayMetrics().density);
	}
}
