package com.dummy.assistant.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewTreeObserver;

import java.util.ArrayList;
import java.util.List;

/**
 * Holds the backdrop, paints it behind the screen, and redraws a glass surface only when
 * it has moved (scrolling, keyboard, animation) or the backdrop has changed.
 */
public final class GlassStage {
    private final View root;
    private final Backdrop backdrop;
    private final float density;
    private final List<GlassDrawable> surfaces = new ArrayList<GlassDrawable>();
    private final int[] at = new int[2];
    private final int[] origin = new int[2];

    public GlassStage(View root, Backdrop backdrop, float density) {
        this.root = root;
        this.backdrop = backdrop;
        this.density = density;
        root.setBackground(new SceneDrawable());
        root.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                refreshMoved();
                return true;
            }
        });
    }

    public Backdrop backdrop() { return backdrop; }
    float density() { return density; }
    int originX() { root.getLocationInWindow(origin); return origin[0]; }
    int originY() { root.getLocationInWindow(origin); return origin[1]; }

    /** Turns a view into glass. Sizes are in dp. */
    public GlassDrawable glass(View view, float radius, float depth, int tint) {
        GlassDrawable d = new GlassDrawable(this, view, radius * density, depth * density, tint);
        view.setBackground(d);
        view.setElevation(5 * density);
        surfaces.add(d);
        return d;
    }

    /** Call after the backdrop picture changes. */
    public void backdropChanged() {
        root.getBackground().invalidateSelf();
        for (GlassDrawable d : surfaces) d.invalidateSelf();
    }

    private void refreshMoved() {
        for (GlassDrawable d : surfaces) {
            View v = d.host();
            if (!v.isShown()) continue;
            v.getLocationInWindow(at);
            // scrolled out of sight: leave it until it comes back
            if (at[1] + v.getHeight() < 0 || at[1] > root.getRootView().getHeight()) continue;
            if (at[0] != d.lastX || at[1] != d.lastY) d.invalidateSelf();
        }
    }

    private final class SceneDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Matrix matrix = new Matrix();

        @Override public void draw(Canvas canvas) {
            float s = backdrop.sharpScale();
            matrix.setScale(s, s);
            canvas.drawBitmap(backdrop.sharp(), matrix, paint);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }
}
