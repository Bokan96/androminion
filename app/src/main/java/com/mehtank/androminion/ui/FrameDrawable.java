package com.mehtank.androminion.ui;

import java.io.IOException;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import android.content.res.Resources;
import android.content.res.Resources.Theme;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.TypedValue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.mehtank.androminion.R;

/**
 * The frame of buttons, boxes and windows in the look "Card frame": a double line with corners that are cut out in an
 * arc, like the title of a card. It is made for drawables in XML, see frame_button.xml. Android can do that from 7.0 on.
 */
public class FrameDrawable extends Drawable {
	private static final float GAP_DP = 1.5f;

	/** What a drawable is made of: Android makes the ones for other views from it */
	private static class State extends ConstantState {
		/** The attribute of the theme with the colours, until applyTheme() has read them */
		int colors;
		int line, gap, top, bottom;
		/** The width of the outer line and of the space inside it, and the radius of the arc in the corners */
		float lineWidth, gapWidth, corner;
		int paddingX, paddingY;
		boolean topOnly;

		State() {
		}

		State(State s) {
			colors = s.colors;
			line = s.line;
			gap = s.gap;
			top = s.top;
			bottom = s.bottom;
			lineWidth = s.lineWidth;
			gapWidth = s.gapWidth;
			corner = s.corner;
			paddingX = s.paddingX;
			paddingY = s.paddingY;
			topOnly = s.topOnly;
		}

		@NonNull
		@Override
		public Drawable newDrawable() {
			return new FrameDrawable(this);
		}

		@Override
		public boolean canApplyTheme() {
			return colors != 0;
		}

		@Override
		public int getChangingConfigurations() {
			return 0;
		}
	}

	private State state;
	private boolean mutated;
	private boolean pressed;

	private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path outer = new Path(), inner = new Path(), middle = new Path();
	private Shader fill;

	/** For the XML */
	public FrameDrawable() {
		this(new State());
	}

	private FrameDrawable(State state) {
		this.state = state;
	}

	@Override
	public void inflate(@NonNull Resources r, @NonNull XmlPullParser parser, @NonNull AttributeSet attrs, @Nullable Theme theme) throws XmlPullParserException, IOException {
		super.inflate(r, parser, attrs, theme);
		TypedArray a = r.obtainAttributes(attrs, R.styleable.FrameDrawable);
		float density = r.getDisplayMetrics().density;
		state.lineWidth = a.getDimension(R.styleable.FrameDrawable_frameLineWidth, 1.25f * density);
		state.gapWidth = GAP_DP * density;
		state.corner = a.getDimension(R.styleable.FrameDrawable_frameCorner, 0);
		state.paddingX = a.getDimensionPixelSize(R.styleable.FrameDrawable_framePaddingX, 0);
		state.paddingY = a.getDimensionPixelSize(R.styleable.FrameDrawable_framePaddingY, 0);
		state.topOnly = a.getBoolean(R.styleable.FrameDrawable_frameTopOnly, false);
		TypedValue colors = a.peekValue(R.styleable.FrameDrawable_frameColors);
		if (colors != null && colors.type == TypedValue.TYPE_ATTRIBUTE)
			state.colors = colors.data;
		a.recycle();
		if (theme != null)
			applyTheme(theme);
	}

	@Override
	public boolean canApplyTheme() {
		return state.canApplyTheme();
	}

	@Override
	public void applyTheme(@NonNull Theme theme) {
		super.applyTheme(theme);
		TypedValue style = new TypedValue();
		if (state.colors == 0 || !theme.resolveAttribute(state.colors, style, true))
			return;
		TypedArray c = theme.obtainStyledAttributes(style.resourceId, R.styleable.FrameColors);
		state.line = c.getColor(R.styleable.FrameColors_frameLine, 0);
		state.gap = c.getColor(R.styleable.FrameColors_frameGap, 0);
		state.top = c.getColor(R.styleable.FrameColors_frameTop, 0);
		state.bottom = c.getColor(R.styleable.FrameColors_frameBottom, 0);
		c.recycle();
		state.colors = 0;
		setFill();
	}

	@Override
	public ConstantState getConstantState() {
		return state;
	}

	@NonNull
	@Override
	public Drawable mutate() {
		if (!mutated && super.mutate() == this) {
			state = new State(state);
			mutated = true;
		}
		return this;
	}

	@Override
	protected void onBoundsChange(@NonNull Rect bounds) {
		setPath(outer, bounds, 0);
		setPath(middle, bounds, state.lineWidth);
		setPath(inner, bounds, state.lineWidth + state.gapWidth);
		setFill();
	}

	/** A pressed button has the light from below */
	private void setFill() {
		Rect b = getBounds();
		fill = new LinearGradient(0, b.top, 0, b.bottom, pressed ? state.bottom : state.top, pressed ? state.top : state.bottom, Shader.TileMode.CLAMP);
	}

	/** @param inset the distance from the edge. The arcs of all lines are around the same point, the corner itself. */
	private void setPath(Path path, Rect b, float inset) {
		path.reset();
		float r = state.corner + inset;
		if (state.corner <= 0 || b.width() < 2 * r || b.height() < 2 * r) {
			path.addRect(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset, Path.Direction.CW);
			return;
		}
		float a = (float) Math.toDegrees(Math.asin(inset / r));
		float sweep = 2 * a - 90;
		addArc(path, b.left, b.top, r, 90 - a, sweep);
		addArc(path, b.right, b.top, r, 180 - a, sweep);
		addArc(path, b.right, b.bottom, r, 270 - a, sweep);
		addArc(path, b.left, b.bottom, r, 360 - a, sweep);
		path.close();
	}

	private static void addArc(Path path, float x, float y, float r, float start, float sweep) {
		path.arcTo(x - r, y - r, x + r, y + r, start, sweep, false);
	}

	@Override
	public void draw(@NonNull Canvas canvas) {
		if (state.topOnly) {
			Rect b = getBounds();
			float y = b.top;
			y = drawStripe(canvas, y, state.lineWidth, state.line);
			y = drawStripe(canvas, y, state.gapWidth, state.gap);
			y = drawStripe(canvas, y, state.lineWidth / 2, state.line);
			paint.setShader(fill);
			drawStripe(canvas, y, b.bottom - y, Color.BLACK);
			paint.setShader(null);
			return;
		}
		drawPath(canvas, outer, state.line);
		drawPath(canvas, middle, state.gap);
		paint.setShader(fill);
		drawPath(canvas, inner, Color.BLACK);
		paint.setShader(null);
	}

	private void drawPath(Canvas canvas, Path path, int color) {
		setColor(color);
		canvas.drawPath(path, paint);
	}

	private float drawStripe(Canvas canvas, float y, float height, int color) {
		setColor(color);
		canvas.drawRect(getBounds().left, y, getBounds().right, y + height, paint);
		return y + height;
	}

	private int alpha = 255;

	private void setColor(int color) {
		paint.setColor(color);
		paint.setAlpha(Color.alpha(color) * alpha / 255);
	}

	@Override
	public boolean getPadding(@NonNull Rect padding) {
		padding.set(state.paddingX, state.paddingY, state.paddingX, state.paddingY);
		return state.paddingX > 0 || state.paddingY > 0;
	}

	@Override
	public boolean isStateful() {
		return true;
	}

	@Override
	protected boolean onStateChange(@NonNull int[] states) {
		boolean isPressed = false;
		for (int s : states)
			isPressed |= s == android.R.attr.state_pressed;
		if (isPressed == pressed)
			return false;
		pressed = isPressed;
		setFill();
		invalidateSelf();
		return true;
	}

	@Override
	public void setAlpha(int alpha) {
		this.alpha = alpha;
		invalidateSelf();
	}

	@Override
	public int getAlpha() {
		return alpha;
	}

	@Override
	public void setColorFilter(@Nullable ColorFilter colorFilter) {
		paint.setColorFilter(colorFilter);
		invalidateSelf();
	}

	@Override
	public int getOpacity() {
		return PixelFormat.TRANSLUCENT;
	}

	@Override
	public void getOutline(@NonNull Outline outline) {
		outline.setRect(getBounds());
		outline.setAlpha(0); // no shadow, it would show in the corners
	}
}
