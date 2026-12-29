package com.dummy.assistant.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import static com.dummy.assistant.ui.Widgets.*;

/** Appearance controls and the assistant shortcuts that used to sit above the chat. */
public final class SettingsScreen {
    /** What only the activity can do. */
    public interface Host {
        void pickPhoto();
        void send(String message);
    }

    public final ScrollView view;
    private final Appearance look;
    private final ColourPicker picker;
    private final EditText hex;
    private final GradientDrawable swatch = new GradientDrawable();
    private final TextView note;
    private final ImageView preview;
    private final TextView noImage, remove;
    private final List<TextView> scenes = new ArrayList<TextView>();
    private int chosen;
    private boolean writing;

    public SettingsScreen(Context c, GlassStage stage, Appearance appearance, final Host host) {
        look = appearance;
        view = new ScrollView(c);
        view.setVerticalScrollBarEnabled(false);
        LinearLayout page = new LinearLayout(c);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 14));
        view.addView(page);

        // ---- appearance: colour
        LinearLayout colour = section(c, stage, page, "Appearance");
        colour.addView(label(c, "Background colour", 13, 0xccffffff));
        picker = new ColourPicker(c);
        colour.addView(picker, params(c, -1, dp(c, 190), 0, 10, 0, 14));

        LinearLayout entry = new LinearLayout(c);
        entry.setGravity(Gravity.CENTER_VERTICAL);
        View sample = new View(c);
        sample.setContentDescription("Colour preview");
        swatch.setCornerRadius(dp(c, 12));
        swatch.setStroke(dp(c, 1), 0x99ffffff);
        sample.setBackground(swatch);
        entry.addView(sample, new LinearLayout.LayoutParams(dp(c, 44), dp(c, 44)));
        hex = new EditText(c);
        hex.setSingleLine(true);
        hex.setTextColor(Color.WHITE);
        hex.setHint("#RRGGBB");
        hex.setHintTextColor(0x99ffffff);
        hex.setTextSize(16);
        hex.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        hex.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        entry.addView(hex, params(c, 0, -2, 8, 0, 8, 0));
        ((LinearLayout.LayoutParams) hex.getLayoutParams()).weight = 1;
        entry.addView(button(c, stage, "Apply", new View.OnClickListener() {
            @Override public void onClick(View v) { apply(); }
        }));
        colour.addView(entry);
        note = label(c, "", 12, 0xccffffff);
        note.setPadding(0, dp(c, 8), 0, 0);
        colour.addView(note);

        // ---- appearance: cinematic themes
        LinearLayout themes = section(c, stage, page, "Cinematic themes");
        LinearLayout row = null;
        for (int i = 0; i < Themes.count(); i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(c);
                themes.addView(row, params(c, -1, -2, 0, 8, 0, 0));
            }
            final int index = i;
            TextView chip = button(c, stage, Themes.NAMES[i], new View.OnClickListener() {
                @Override public void onClick(View v) {
                    look.useTheme(index);
                    refresh();
                }
            });
            chip.setPadding(dp(c, 12), 0, dp(c, 12), 0);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable dot = new GradientDrawable(GradientDrawable.Orientation.TL_BR, Themes.colours(i));
            dot.setCornerRadius(dp(c, 8));
            dot.setStroke(dp(c, 1), 0x73ffffff);
            dot.setBounds(0, 0, dp(c, 26), dp(c, 26));
            chip.setCompoundDrawables(dot, null, null, null);
            chip.setCompoundDrawablePadding(dp(c, 10));
            row.addView(chip, params(c, 0, dp(c, 48), 0, 0, 8, 0));
            ((LinearLayout.LayoutParams) chip.getLayoutParams()).weight = 1;
            scenes.add(chip);
        }
        // keep a lone last chip the same width as the others
        if (Themes.count() % 2 != 0) {
            row.addView(new View(c), params(c, 0, 1, 0, 0, 8, 0));
            ((LinearLayout.LayoutParams) row.getChildAt(1).getLayoutParams()).weight = 1;
        }

        // ---- appearance: picture
        LinearLayout image = section(c, stage, page, "Background image");
        preview = new ImageView(c);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setContentDescription("Image preview");
        image.addView(preview, params(c, dp(c, 110), dp(c, 190), 0, 4, 0, 10));
        noImage = label(c, "No image chosen.", 13, 0xccffffff);
        noImage.setPadding(0, 0, 0, dp(c, 10));
        image.addView(noImage);
        image.addView(button(c, stage, "Choose background image", new View.OnClickListener() {
            @Override public void onClick(View v) { host.pickPhoto(); }
        }));
        remove = button(c, stage, "Remove image", new View.OnClickListener() {
            @Override public void onClick(View v) {
                look.removePhoto();
                refresh();
            }
        });
        image.addView(remove, params(c, -1, -2, 0, 8, 0, 0));

        page.addView(button(c, stage, "Reset appearance", new View.OnClickListener() {
            @Override public void onClick(View v) {
                look.reset();
                refresh();
            }
        }), params(c, -1, -2, 0, 0, 0, 12));

        // ---- the former Memory and Network buttons
        LinearLayout assistant = section(c, stage, page, "Assistant");
        assistant.addView(button(c, stage, "Memory: what Dummy has learned", new View.OnClickListener() {
            @Override public void onClick(View v) { host.send("what do you know?"); }
        }), params(c, -1, -2, 0, 4, 0, 0));
        assistant.addView(button(c, stage, "Neural network status", new View.OnClickListener() {
            @Override public void onClick(View v) { host.send("network status"); }
        }), params(c, -1, -2, 0, 8, 0, 0));

        picker.setListener(new ColourPicker.Listener() {
            @Override public void picked(int value) { show(value, true); }
        });
        hex.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                Integer value = HexColour.parse(s.toString());
                // only a full code updates the preview while typing
                if (!writing && value != null && s.toString().replace("#", "").length() == 6) {
                    picker.setColour(value);
                    show(value, false);
                }
            }
        });
        refresh();
    }

    private void show(int colour, boolean writeHex) {
        chosen = colour;
        swatch.setColor(colour);
        if (writeHex) {
            writing = true;
            hex.setText(HexColour.format(colour));
            writing = false;
        }
        note.setText(HexColour.readable(colour) == colour ? "Tap Apply to use this colour."
                : "Light colours are darkened when applied, so white text stays readable.");
    }

    private void apply() {
        Integer value = HexColour.parse(hex.getText().toString());
        if (value == null) {
            note.setText("That is not a HEX colour. Use # and six characters, 0-9 or A-F.");
            return;
        }
        picker.setColour(value);
        show(value, true);
        look.useColour(value);
        refresh();
        note.setText("Applied " + HexColour.format(value)
                + (HexColour.readable(value) == value ? "." : ", darkened for readability."));
    }

    /** Brings every control in line with the saved choice. */
    public void refresh() {
        int colour = look.colour();
        picker.setColour(colour);
        show(colour, true);
        android.graphics.Bitmap thumbnail = look.thumbnail();
        preview.setImageBitmap(thumbnail);
        preview.setVisibility(thumbnail == null ? View.GONE : View.VISIBLE);
        noImage.setVisibility(thumbnail == null ? View.VISIBLE : View.GONE);
        remove.setVisibility(thumbnail == null ? View.GONE : View.VISIBLE);
        for (int i = 0; i < scenes.size(); i++) {
            boolean on = look.mode() == Appearance.Mode.SCENE && look.theme() == i;
            scenes.get(i).setText((on ? "\u2022 " : "") + Themes.NAMES[i]);
        }
    }
}
