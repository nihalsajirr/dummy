package com.dummy.assistant.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * The picture behind the interface. It is kept twice: a sharp copy that is shown, and a
 * small blurred copy that every glass surface samples. Both are rebuilt only when the
 * background changes, so no blurring happens while the app is being used.
 */
public final class Backdrop {
    private static final int SHARP_DIVIDER = 2;
    private static final int BLUR_DIVIDER = 8;

    private final int width, height;
    private Bitmap sharp, blurred;

    /** @param width, height full screen size in pixels */
    public Backdrop(int width, int height) {
        this.width = Math.max(width, 8);
        this.height = Math.max(height, 8);
        // nothing is drawn until the saved choice is applied, so startup renders only once
    }

    public void showColour(int colour) {
        Bitmap b = Bitmap.createBitmap(width / SHARP_DIVIDER, height / SHARP_DIVIDER, Bitmap.Config.ARGB_8888);
        new Canvas(b).drawColor(colour);
        use(b, false);
    }



    public Bitmap sharp() { return sharp; }
    public Bitmap blurred() { return blurred; }
    /** Screen pixels per pixel of each copy. */
    public float sharpScale() { return (float) width / sharp.getWidth(); }
    public float blurScale() { return (float) width / blurred.getWidth(); }

    public void showTheme(int index) {
        Bitmap b = Bitmap.createBitmap(width / SHARP_DIVIDER, height / SHARP_DIVIDER, Bitmap.Config.ARGB_8888);
        paintTheme(new Canvas(b), b.getWidth(), b.getHeight(), index);
        use(b, true);
    }

    /** Shows a user picture, cropped to fill the screen. */
    public void showPhoto(Bitmap photo) {
        Bitmap b = Bitmap.createBitmap(width / SHARP_DIVIDER, height / SHARP_DIVIDER, Bitmap.Config.ARGB_8888);
        float scale = Math.max((float) b.getWidth() / photo.getWidth(), (float) b.getHeight() / photo.getHeight());
        float w = photo.getWidth() * scale, h = photo.getHeight() * scale;
        float left = (b.getWidth() - w) / 2, top = (b.getHeight() - h) / 2;
        new Canvas(b).drawBitmap(photo, null, new RectF(left, top, left + w, top + h),
                new Paint(Paint.FILTER_BITMAP_FLAG));
        use(b, true);
    }

    /** @param dim darken the visible copy a little (the glass samples the undimmed light) */
    private void use(Bitmap b, boolean dim) {
        sharp = b;
        Bitmap small = Bitmap.createScaledBitmap(b, Math.max(1, width / BLUR_DIVIDER),
                Math.max(1, height / BLUR_DIVIDER), true);
        int w = small.getWidth(), h = small.getHeight();
        int[] pixels = new int[w * h];
        small.getPixels(pixels, 0, w, 0, 0, w, h);
        Blur.box(pixels, w, h, Math.max(2, w / 60), 3);
        Blur.lift(pixels, 1.12f, 6);
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(pixels, 0, w, 0, 0, w, h);
        blurred = out;
        if (dim) new Canvas(b).drawColor(0x24000000);
    }

    /** A diagonal gradient, two soft lights and two large faint discs whose edges the glass can bend. */
    private static void paintTheme(Canvas c, int w, int h, int index) {
        int i = index >= 0 && index < Themes.count() ? index : 0;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        p.setShader(new LinearGradient(0, 0, w * 0.7f, h, Themes.BASE[i], null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        int first = Themes.LIGHT[i][0], second = Themes.LIGHT[i][1];
        glow(c, p, w * 0.95f, h * 0.12f, w * 0.95f, first);
        glow(c, p, w * 0.02f, h * 0.74f, w * 1.05f, second);
        disc(c, p, w * 1.08f, h * 0.36f, w * 0.72f, first, 0x42);
        disc(c, p, -w * 0.12f, h * 0.90f, w * 0.80f, second, 0x4a);
        disc(c, p, w * 0.20f, -h * 0.03f, w * 0.42f, first, 0x30);
    }

    private static void glow(Canvas c, Paint p, float x, float y, float r, int colour) {
        p.setShader(new RadialGradient(x, y, r, (colour & 0x00ffffff) | 0x73000000,
                colour & 0x00ffffff, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
    }

    private static void disc(Canvas c, Paint p, float x, float y, float r, int colour, int strength) {
        int rgb = colour & 0x00ffffff;
        p.setShader(new LinearGradient(x - r, y - r, x + r * 0.4f, y + r,
                rgb | strength << 24, rgb | 0x05000000, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
    }
}
