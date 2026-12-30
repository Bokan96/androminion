package com.mehtank.androminion.ui;

import java.util.ArrayDeque;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.Achievements.Achievement;
import com.mehtank.androminion.util.ExpansionIcons;
import com.mehtank.androminion.util.SoundEffects;

/**
 * An achievement that was just unlocked, at the top of the table: a golden seal with a ribbon is pressed on, a frame
 * like that of a card unrolls from it, and after a few seconds it rolls up again. Several of them follow one another.
 * A tap closes it.
 */
public class AchievementNotice extends FrameLayout {
    private static final long IN_MS = 460, SHINE_MS = 650, OUT_MS = 220, STAY_MS = 3800, STAY_WITH_MORE_MS = 2600;
    /** Which part of the time each thing takes when it comes: the seal, the frame, the text */
    private static final float SEAL_UNTIL = 0.6f, FRAME_FROM = 0.3f, TEXT_FROM = 0.65f;
    private static final float MAX_WIDTH_DP = 440;
    private static final int EXPANSION_ICON_DP = 18;
    /** A soft shadow sets it off from the names and numbers behind it */
    private static final int SHADOW_DP = 9, SHADOW_ALPHA = 20, SHADOW_ALPHA_LIGHT = 7;

    private final ArrayDeque<Achievement> waiting = new ArrayDeque<Achievement>();
    private final Runnable leave = this::leave;
    private final TimeInterpolator pop = new OvershootInterpolator(2.2f), roll = new DecelerateInterpolator(1.8f);

    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int shadowAlpha;
    private final RectF shadowBounds = new RectF();
    private final Drawable frame;
    private final SealDrawable seal;
    private View sealView, box;
    private TextView text;
    private ImageView expansionIcon;

    private Achievement shown;
    private long shownSince;
    private boolean leaving;
    private ValueAnimator animator;
    /** How far the frame is unrolled, from 0 to 1 */
    private float unrolled;

    public AchievementNotice(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray look = context.obtainStyledAttributes(new int[] { R.attr.noticeBackground });
        frame = look.getDrawable(0).mutate();
        look.recycle();
        seal = new SealDrawable(context);
        boolean darkText = ColorUtils.calculateLuminance(CardView.getThemeColor(context, R.attr.tableTextColor)) < 0.5;
        shadowAlpha = darkText ? SHADOW_ALPHA_LIGHT : SHADOW_ALPHA;
        setWillNotDraw(false);
        SoundEffects.setGoesBack(this, true);
        SoundEffects.setOnClickListener(this, v -> leave());
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        sealView = findViewById(R.id.achievementSeal);
        sealView.setBackground(seal);
        box = findViewById(R.id.achievementBox);
        text = findViewById(R.id.achievementText);
        expansionIcon = findViewById(R.id.achievementExpansion);
    }

    /** Shows it as soon as those before it have gone, and the game can be seen */
    public void show(Achievement achievement) {
        waiting.add(achievement);
        if (shown == null)
            showNext();
        else if (!leaving)
            stay();
    }

    private void showNext() {
        if (shown != null || waiting.isEmpty() || getWindowVisibility() != VISIBLE)
            return;
        shown = waiting.remove();
        leaving = false;
        text.setText(shown.text);
        seal.setIcon(shown.icon);
        Drawable expansion = ExpansionIcons.getNewest(getContext(), shown.expansion, EXPANSION_ICON_DP);
        if (expansion != null)
            expansion.setTint(CardView.getThemeColor(getContext(), R.attr.tableMutedTextColor));
        expansionIcon.setImageDrawable(expansion);
        expansionIcon.setVisibility(expansion != null ? VISIBLE : GONE);
        setVisibility(VISIBLE);
        announceForAccessibility(getContext().getString(R.string.achievement_unlocked) + ": " + text.getText());
        if (CardView.animationsOn(getContext())) {
            setProgress(0);
            animate(0, 1, IN_MS, this::shine);
        } else {
            setProgress(1);
        }
        SoundEffects.play(getContext(), SoundEffects.Sound.ACHIEVEMENT);
        shownSince = SystemClock.uptimeMillis();
        stay();
    }

    /** Until its time is over, which is shorter if another one is waiting */
    private void stay() {
        removeCallbacks(leave);
        long time = waiting.isEmpty() ? STAY_MS : STAY_WITH_MORE_MS;
        postDelayed(leave, Math.max(0, shownSince + time - SystemClock.uptimeMillis()));
    }

    private void leave() {
        if (shown == null || leaving)
            return;
        removeCallbacks(leave);
        leaving = true;
        seal.setShine(0);
        if (CardView.animationsOn(getContext()))
            animate(1, 0, OUT_MS, this::close);
        else
            close();
    }

    private void close() {
        setVisibility(GONE);
        shown = null;
        leaving = false;
        showNext();
    }

    /** A gleam goes over the seal once */
    private void shine() {
        start(ValueAnimator.ofFloat(0, 1), SHINE_MS, a -> seal.setShine((Float) a.getAnimatedValue()), null);
    }

    private void animate(float from, float to, long time, Runnable then) {
        start(ValueAnimator.ofFloat(from, to), time, a -> setProgress((Float) a.getAnimatedValue()), then);
    }

    private void start(ValueAnimator next, long time, ValueAnimator.AnimatorUpdateListener onUpdate, Runnable then) {
        if (animator != null) {
            animator.removeAllListeners();
            animator.cancel();
        }
        animator = next;
        next.setDuration(time);
        next.setInterpolator(new LinearInterpolator()); // each part has its own, see setProgress()
        next.addUpdateListener(onUpdate);
        next.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (then != null)
                    then.run();
            }
        });
        next.start();
    }

    /** @param progress 0 when nothing can be seen yet, 1 when all of it is there */
    private void setProgress(float progress) {
        float pressed = part(progress, 0, SEAL_UNTIL);
        float scale = 0.3f + 0.7f * (leaving ? pressed : pop.getInterpolation(pressed));
        sealView.setScaleX(scale);
        sealView.setScaleY(scale);
        sealView.setRotation(-35 * (1 - roll.getInterpolation(pressed)));
        sealView.setAlpha(Math.min(1, 2.5f * pressed));
        unrolled = roll.getInterpolation(part(progress, FRAME_FROM, 1));
        box.setAlpha(part(progress, TEXT_FROM, 1));
        updateFrame();
    }

    private static float part(float progress, float from, float to) {
        return Math.max(0, Math.min(1, (progress - from) / (to - from)));
    }

    private void updateFrame() {
        frame.setBounds(box.getLeft(), box.getTop(), box.getLeft() + Math.round(box.getWidth() * unrolled), box.getBottom());
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        // Behind the seal until it's long enough for its corners
        if (frame.getBounds().width() <= sealView.getWidth() / 2)
            return;
        float density = getResources().getDisplayMetrics().density;
        shadow.setColor(Color.argb(Math.round(shadowAlpha * unrolled), 0, 0, 0));
        for (int i = SHADOW_DP; i > 0; i--) {
            float out = i * density, down = 2 * density;
            shadowBounds.set(frame.getBounds());
            shadowBounds.inset(-out, -out);
            shadowBounds.offset(0, down);
            canvas.drawRoundRect(shadowBounds, out, out, shadow);
        }
        frame.draw(canvas);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        updateFrame();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = Math.min(MeasureSpec.getSize(widthMeasureSpec), Math.round(MAX_WIDTH_DP * getResources().getDisplayMetrics().density));
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightMeasureSpec);
    }

    /** Behind another app, it waits until the player is back */
    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) {
            if (shown == null)
                post(this::showNext);
        } else if (shown != null) {
            if (!leaving)
                waiting.addFirst(shown);
            shown = null;
            leaving = false;
            removeCallbacks(leave);
            if (animator != null) {
                animator.removeAllListeners();
                animator.cancel();
            }
            seal.setShine(0);
            setVisibility(GONE);
        }
    }
}
