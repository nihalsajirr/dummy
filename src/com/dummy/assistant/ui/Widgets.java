package com.dummy.assistant.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small building blocks shared by the screens. */
public final class Widgets {
    public static final int CLEAR = 0x12ffffff, SMOKE = 0x4a000000;

    private Widgets() {}

    public static int dp(Context c, float value) {
        return (int) (c.getResources().getDisplayMetrics().density * value + 0.5f);
    }

    public static TextView label(Context c, String text, float size, int colour) {
        TextView v = new TextView(c);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(colour);
        return v;
    }

    /** Margins are in dp; width and height are already pixels or -1/-2. */
    public static LinearLayout.LayoutParams params(Context c, int width, int height,
                                                   int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height);
        p.setMargins(dp(c, left), dp(c, top), dp(c, right), dp(c, bottom));
        return p;
    }

    /** Sinks a little while held, then glints when tapped. */
    public static void pressable(View view, final GlassDrawable glass, final View.OnClickListener action) {
        view.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                glass.glint();
                action.onClick(v);
            }
        });
        view.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                int what = e.getActionMasked();
                if (what == MotionEvent.ACTION_DOWN) {
                    v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start();
                } else if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
                }
                return false; // the click still happens
            }
        });
    }

    /** A capsule-shaped glass button. */
    public static TextView button(Context c, GlassStage stage, String text, View.OnClickListener action) {
        TextView b = label(c, text, 14, Color.WHITE);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 44));
        b.setPadding(dp(c, 18), dp(c, 8), dp(c, 18), dp(c, 8));
        pressable(b, stage.glass(b, 16, 9, CLEAR), action);
        return b;
    }

    /** A glass panel with a heading, for one section of a screen. */
    public static LinearLayout section(Context c, GlassStage stage, LinearLayout parent, String heading) {
        LinearLayout panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(c, 18), dp(c, 16), dp(c, 18), dp(c, 18));
        stage.glass(panel, 22, 12, SMOKE);
        if (heading != null) {
            TextView title = label(c, heading, 18, Color.WHITE);
            title.setPadding(0, 0, 0, dp(c, 6));
            panel.addView(title);
        }
        parent.addView(panel, params(c, -1, -2, 0, 0, 0, 12));
        return panel;
    }
}
