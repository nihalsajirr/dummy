package com.dummy.assistant.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

/** A shade square with a hue bar below it. */
public final class ColourPicker extends View {
    public interface Listener {
        void picked(int colour);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] hsv = new float[3];
    private final float unit;
    private Listener listener;
    private boolean onHueBar;

    public ColourPicker(Context context) {
        super(context);
        unit = context.getResources().getDisplayMetrics().density;
    }

    public void setListener(Listener l) { listener = l; }

    public void setColour(int colour) {
        float hue = hsv[0];
        Color.colorToHSV(colour, hsv);
        if (hsv[1] == 0) hsv[0] = hue; // greys have no hue of their own
        invalidate();
    }

    private float squareBottom() { return getHeight() - 40 * unit; }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), bottom = squareBottom(), barTop = getHeight() - 26 * unit;
        int pure = Color.HSVToColor(new float[]{hsv[0], 1f, 1f});
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff000000);
        paint.setShader(new LinearGradient(0, 0, w, 0, Color.WHITE, pure, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, bottom, paint);
        paint.setShader(new LinearGradient(0, 0, 0, bottom, 0x00000000, 0xff000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, bottom, paint);
        paint.setShader(new LinearGradient(0, 0, w, 0, new int[]{0xffff0000, 0xffffff00, 0xff00ff00,
                0xff00ffff, 0xff0000ff, 0xffff00ff, 0xffff0000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, barTop, w, getHeight(), paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * unit);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(hsv[1] * w, (1 - hsv[2]) * bottom, 8 * unit, paint);
        float x = hsv[0] / 360f * w;
        canvas.drawRect(x - 4 * unit, barTop, x + 4 * unit, getHeight(), paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            onHueBar = e.getY() > squareBottom() + 7 * unit;
            // stop the page scrolling while a colour is being dragged
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) return true;
        float x = Math.max(0, Math.min(1, e.getX() / getWidth()));
        if (onHueBar) {
            hsv[0] = x * 359.9f;
        } else {
            hsv[1] = x;
            hsv[2] = 1 - Math.max(0, Math.min(1, e.getY() / squareBottom()));
        }
        invalidate();
        if (listener != null) listener.picked(Color.HSVToColor(hsv));
        return true;
    }
}
