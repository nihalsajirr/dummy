package com.dummy.assistant.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.View;

/** A glass background for any view. It knows where the view is, so it samples what is behind. */
public final class GlassDrawable extends Drawable {
    private final GlassStage stage;
    private final View host;
    private final float radius, depth;
    private final int tint;
    private final GlassPainter painter = new GlassPainter();
    private final int[] at = new int[2];
    private float sweep = -1;
    private ValueAnimator animator;
    int lastX = Integer.MIN_VALUE, lastY = Integer.MIN_VALUE;

    GlassDrawable(GlassStage stage, View host, float radius, float depth, int tint) {
        this.stage = stage;
        this.host = host;
        this.radius = radius;
        this.depth = depth;
        this.tint = tint;
    }

    View host() { return host; }

    @Override
    public void draw(Canvas canvas) {
        host.getLocationInWindow(at);
        lastX = at[0];
        lastY = at[1];
        painter.draw(canvas, stage.backdrop(), at[0] - stage.originX(), at[1] - stage.originY(),
                getBounds().width(), getBounds().height(), radius, depth, stage.density(), tint, sweep);
    }

    /** Runs a highlight once around the edge. */
    public void glint() {
        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(800);
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                sweep = (Float) a.getAnimatedValue();
                invalidateSelf();
            }
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                sweep = -1;
                invalidateSelf();
            }
        });
        animator.start();
    }

    /** Lets Android cast a soft shadow of the right shape without redrawing anything. */
    @Override public void getOutline(Outline outline) {
        outline.setRoundRect(getBounds(), Math.min(radius, getBounds().height() / 2f));
        outline.setAlpha(0.42f);
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
