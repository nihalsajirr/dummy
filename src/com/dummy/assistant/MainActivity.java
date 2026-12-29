package com.dummy.assistant;

import android.animation.ObjectAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.dummy.assistant.ui.AboutScreen;
import com.dummy.assistant.ui.Appearance;
import com.dummy.assistant.ui.Backdrop;
import com.dummy.assistant.ui.GlassDrawable;
import com.dummy.assistant.ui.GlassStage;
import com.dummy.assistant.ui.SettingsScreen;
import com.dummy.assistant.ui.Widgets;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The chat screen, navigation drawer, Settings and About. Messages are processed as before. */
public class MainActivity extends Activity implements SettingsScreen.Host {
    private static final int PICK_PHOTO = 1;
    private static final int HOME = 0, SETTINGS = 1, ABOUT = 2;
    private static final String[] TITLES = {"Home", "Settings", "About Dummy"};
    private static final int SMOKE = Widgets.SMOKE;

    private LinearLayout messages;
    private ScrollView scroll;
    private EditText input;
    private GlassStage stage;
    private Appearance look;
    private SettingsScreen settings;
    private final View[] screens = new View[3];
    private TextView screenTitle;
    private View scrim, drawer;
    private ObjectAnimator floating;
    private int current = HOME;
    // one thread for thinking, so the screen never freezes and messages stay in order
    private static final ExecutorService THINKER = Executors.newSingleThreadExecutor();

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FrameLayout root = new FrameLayout(this);
        root.setFitsSystemWindows(true);
        android.util.DisplayMetrics screen = getResources().getDisplayMetrics();
        stage = new GlassStage(root, new Backdrop(screen.widthPixels, screen.heightPixels), screen.density);
        look = new Appearance(this, stage);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(header(), params(-1, dp(60), 14, 10, 14, 0));

        LinearLayout chat = new LinearLayout(this);
        chat.setOrientation(LinearLayout.VERTICAL);
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(dp(24));
        messages = new LinearLayout(this);
        messages.setOrientation(LinearLayout.VERTICAL);
        messages.setPadding(dp(14), dp(12), dp(14), dp(12));
        scroll.addView(messages);
        chat.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        chat.addView(inputBar(), params(-1, -2, 12, 4, 12, 12));

        settings = new SettingsScreen(this, stage, look, this);
        screens[HOME] = chat;
        screens[SETTINGS] = settings.view;
        screens[ABOUT] = new AboutScreen(this, stage).view;
        FrameLayout pages = new FrameLayout(this);
        for (View page : screens) pages.addView(page, new FrameLayout.LayoutParams(-1, -1));
        screens[SETTINGS].setVisibility(View.GONE);
        screens[ABOUT].setVisibility(View.GONE);
        column.addView(pages, new LinearLayout.LayoutParams(-1, 0, 1f));

        root.addView(column, new FrameLayout.LayoutParams(-1, -1));
        addDrawer(root);
        setContentView(root);
        // the backdrop fills the screen, so the window needs no background layer of its own
        getWindow().setBackgroundDrawable(null);
        look.restore();

        addMessage("Dummy", "Hi! I'm Dummy. Say hello to get started.", false);
    }

    // ---------------------------------------------------------------- navigation

    private View header() {
        FrameLayout bar = new FrameLayout(this);
        stage.glass(bar, 24, 12, SMOKE);

        TextView menu = Widgets.label(this, "\u2630", 22, Color.WHITE);
        menu.setGravity(Gravity.CENTER);
        menu.setContentDescription("Open menu");
        Widgets.pressable(menu, stage.glass(menu, 16, 9, Widgets.CLEAR), new View.OnClickListener() {
            @Override public void onClick(View v) { openDrawer(); }
        });
        FrameLayout.LayoutParams left = new FrameLayout.LayoutParams(dp(44), dp(44),
                Gravity.START | Gravity.CENTER_VERTICAL);
        left.leftMargin = dp(8);
        bar.addView(menu, left);

        ImageView icon = new ImageView(this);
        icon.setImageResource(getApplicationInfo().icon);
        icon.setContentDescription("Dummy");
        bar.addView(icon, logoPlace());
        floating = ObjectAnimator.ofFloat(icon, "translationY", 0f, -dp(2), 0f);
        floating.setDuration(2800);
        floating.setRepeatCount(3); // a short drift, then rest to spare the battery

        screenTitle = Widgets.label(this, "", 14, 0xd9ffffff);
        bar.addView(screenTitle, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        return bar;
    }

    private FrameLayout.LayoutParams logoPlace() {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(40), dp(40),
                Gravity.END | Gravity.CENTER_VERTICAL);
        p.rightMargin = dp(10);
        return p;
    }

    private void addDrawer(FrameLayout root) {
        scrim = new View(this);
        scrim.setBackgroundColor(0x99000000);
        scrim.setContentDescription("Close menu");
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeDrawer(); }
        });
        scrim.setVisibility(View.GONE);
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(24), dp(16), dp(16));
        panel.setClickable(true); // taps on the panel must not reach the screen behind
        stage.glass(panel, 22, 12, SMOKE);
        for (int i = 0; i < TITLES.length; i++) {
            final int target = i;
            TextView item = Widgets.button(this, stage, TITLES[i], new View.OnClickListener() {
                @Override public void onClick(View v) {
                    closeDrawer();
                    show(target);
                }
            });
            item.setGravity(Gravity.CENTER_VERTICAL);
            panel.addView(item, params(-1, dp(52), 0, 0, 0, 10));
        }
        drawer = panel;
        drawer.setVisibility(View.GONE);
        int width = Math.min(dp(280), (int) (getResources().getDisplayMetrics().widthPixels * 0.8));
        root.addView(drawer, new FrameLayout.LayoutParams(width, -1, Gravity.START));
    }

    private void openDrawer() {
        hideKeyboard();
        scrim.animate().cancel();
        drawer.animate().cancel();
        scrim.setVisibility(View.VISIBLE);
        scrim.setAlpha(0f);
        scrim.animate().alpha(1f).setDuration(220).start();
        drawer.setVisibility(View.VISIBLE);
        drawer.setTranslationX(-drawer.getLayoutParams().width);
        drawer.animate().translationX(0f).setDuration(240).setInterpolator(new DecelerateInterpolator()).start();
    }

    private void closeDrawer() {
        scrim.animate().alpha(0f).setDuration(180).withEndAction(new Runnable() {
            @Override public void run() { scrim.setVisibility(View.GONE); }
        }).start();
        drawer.animate().translationX(-drawer.getLayoutParams().width).setDuration(200)
                .withEndAction(new Runnable() {
                    @Override public void run() { drawer.setVisibility(View.GONE); }
                }).start();
    }

    private void show(int target) {
        if (target == current) return;
        hideKeyboard();
        if (target == SETTINGS) settings.refresh();
        screens[current].setVisibility(View.GONE);
        current = target;
        screenTitle.setText(target == HOME ? "" : TITLES[target]);
        screens[target].setVisibility(View.VISIBLE);
        screens[target].setAlpha(0f);
        screens[target].animate().alpha(1f).setDuration(220).start();
    }

    @Override
    public void onBackPressed() {
        if (drawer.getVisibility() == View.VISIBLE) closeDrawer();
        else if (current != HOME) show(HOME);
        else super.onBackPressed();
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus == null) return;
        InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        keyboard.hideSoftInputFromWindow(focus.getWindowToken(), 0);
    }

    // ---------------------------------------------------------------- chat input

    private View inputBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(6), dp(6), dp(6), dp(6));
        final GlassDrawable barGlass = stage.glass(bar, 26, 12, SMOKE);
        input = new EditText(this);
        input.setSingleLine(true);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(0x99ffffff);
        input.setHint("Type a message...");
        input.setTextSize(16f);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setPadding(dp(16), 0, dp(10), 0);
        input.setBackground(null);
        bar.addView(input, new LinearLayout.LayoutParams(0, dp(48), 1f));

        TextView send = Widgets.label(this, "\u2191", 24, Color.WHITE);
        send.setGravity(Gravity.CENTER);
        send.setContentDescription("Send");
        Widgets.pressable(send, stage.glass(send, 24, 10, 0x30ffffff), new View.OnClickListener() {
            @Override public void onClick(View v) {
                barGlass.glint();
                sendMessage();
            }
        });
        bar.addView(send, new LinearLayout.LayoutParams(dp(48), dp(48)));

        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId != EditorInfo.IME_ACTION_SEND) return false;
                sendMessage();
                return true;
            }
        });
        return bar;
    }

    // ---------------------------------------------------------------- messages

    private void sendMessage() {
        final String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        input.setText("");
        submit(text);
    }

    private void submit(final String text) {
        addMessage("You", text, true);
        THINKER.execute(new Runnable() {
            @Override public void run() {
                String answer;
                try {
                    answer = Engine.brain(getApplicationContext()).respond(text);
                } catch (Exception e) {
                    answer = "Something went wrong inside my engine: " + e.getClass().getSimpleName();
                }
                final String reply = answer;
                runOnUiThread(new Runnable() {
                    @Override public void run() { addMessage("Dummy", reply, false); }
                });
            }
        });
    }

    private void addMessage(String who, String text, boolean mine) {
        TextView bubble = new TextView(this);
        SpannableString content = new SpannableString(who + "\n" + text);
        content.setSpan(new RelativeSizeSpan(0.75f), 0, who.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        content.setSpan(new ForegroundColorSpan(0xa6ffffff), 0, who.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        bubble.setText(content);
        bubble.setTextColor(Color.WHITE);
        bubble.setTextSize(15f);
        bubble.setLineSpacing(dp(2), 1f);
        bubble.setShadowLayer(dp(3), 0, dp(1), 0x99000000);
        bubble.setPadding(dp(18), dp(11), dp(18), dp(12));
        // yours: clear glass on the right. Dummy's: smoked glass on the left.
        GlassDrawable glass = stage.glass(bubble, 20, 11, mine ? 0x24ffffff : SMOKE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.gravity = mine ? Gravity.END : Gravity.START;
        p.setMargins(mine ? dp(36) : 0, 0, mine ? 0 : dp(36), dp(12));
        bubble.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.82));
        messages.addView(bubble, p);

        bubble.setAlpha(0f);
        bubble.setTranslationY(dp(16));
        bubble.animate().alpha(1f).translationY(0f).setDuration(260)
                .setInterpolator(new DecelerateInterpolator()).start();
        glass.glint();
        scroll.post(new Runnable() {
            @Override public void run() { scroll.fullScroll(View.FOCUS_DOWN); }
        });
    }

    // ---------------------------------------------------------------- requests from Settings

    @Override
    public void send(String message) {
        show(HOME);
        submit(message);
    }

    @Override
    public void pickPhoto() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, PICK_PHOTO);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "No photo picker is available", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK_PHOTO || result != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        new Thread(new Runnable() {
            @Override public void run() {
                final Bitmap photo = look.importPhoto(uri);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (photo == null) {
                            Toast.makeText(MainActivity.this, "That picture could not be opened",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        look.usePhoto(photo);
                        settings.refresh();
                    }
                });
            }
        }).start();
    }

    // ---------------------------------------------------------------- small helpers

    @Override
    protected void onResume() {
        super.onResume();
        floating.start();
    }

    @Override
    protected void onPause() {
        floating.cancel();
        super.onPause();
    }

    private LinearLayout.LayoutParams params(int width, int height, int left, int top, int right, int bottom) {
        return Widgets.params(this, width, height, left, top, right, bottom);
    }

    private int dp(float value) {
        return Widgets.dp(this, value);
    }
}
