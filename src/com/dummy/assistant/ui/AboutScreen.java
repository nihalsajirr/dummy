package com.dummy.assistant.ui;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import static com.dummy.assistant.ui.Widgets.*;

/** Facts about this app, read from the installed package where possible. */
public final class AboutScreen {
    public final ScrollView view;

    public AboutScreen(Context c, GlassStage stage) {
        view = new ScrollView(c);
        LinearLayout page = new LinearLayout(c);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 14));
        view.addView(page);

        LinearLayout top = section(c, stage, page, null);
        top.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView icon = new ImageView(c);
        icon.setImageResource(c.getApplicationInfo().icon);
        top.addView(icon, new LinearLayout.LayoutParams(dp(c, 96), dp(c, 96)));
        TextView name = label(c, c.getApplicationInfo().loadLabel(c.getPackageManager()).toString(),
                24, Color.WHITE);
        name.setPadding(0, dp(c, 10), 0, 0);
        top.addView(name);

        String version = "unknown", build = "unknown";
        try {
            PackageInfo info = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            version = info.versionName;
            build = String.valueOf(info.versionCode);
        } catch (PackageManager.NameNotFoundException ignored) {
            // cannot happen for the running app
        }
        LinearLayout details = section(c, stage, page, "Details");
        row(c, details, "Version", version);
        row(c, details, "Build number", build);
        row(c, details, "Package name", c.getPackageName());

        LinearLayout about = section(c, stage, page, "Description");
        about.addView(label(c, "A small experimental AI built from scratch. It learns facts you teach it, "
                + "reasons over them, does arithmetic and keeps its memory on this phone. It uses no "
                + "external AI service and no pretrained model.", 14, Color.WHITE));

        LinearLayout status = section(c, stage, page, "Development status");
        status.addView(label(c, "Early prototype. It understands simple English sentences only. Its grammar "
                + "rules are written by hand. Its neural network only predicts likely next words and is "
                + "not used to answer questions.", 14, Color.WHITE));
    }

    private void row(Context c, LinearLayout panel, String name, String value) {
        TextView key = label(c, name, 12, 0xb3ffffff);
        key.setPadding(0, dp(c, 8), 0, 0);
        panel.addView(key);
        panel.addView(label(c, value, 15, Color.WHITE));
    }
}
