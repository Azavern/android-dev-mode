package com.devmode.toggle;

import static com.devmode.toggle.ColorUtils.mix;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;

public final class MainActivity extends Activity {
    private static final String DEVELOPER_MODE = Settings.Global.DEVELOPMENT_SETTINGS_ENABLED;
    private static final int OFF = 0;
    private static final int ON = 1;
    private static final int UNKNOWN = -1;

    private static final int PICK_PHOTO = 10;
    private BackgroundPhoto photos;
    private View modeToggle;
    private ModeIndicator indicator;
    private TextView title, cardTitle, subtitle, hint;
    private GradientDrawable gradient, card, button;
    private ValueAnimator transition;
    private int displayed = UNKNOWN;
    private float progress;
    private Button openSettings;
    private View grantNotice;
    private TextView feedback;
    private boolean observing;

    private final ContentObserver settingsObserver = new ContentObserver(
            new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            if (observing) {
                refresh();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        configureWindow();
        photos = new BackgroundPhoto(this);
        updatePhoto(null, false);
        findViewById(R.id.background_menu).setOnClickListener(view ->
                new AlertDialog.Builder(this)
                        .setTitle(R.string.background_menu)
                        .setItems(new String[]{getString(R.string.select_photo),
                                getString(R.string.reset_photo)}, (dialog, index) -> {
                            if (index == 0) pickPhoto();
                            else updatePhoto(null, true);
                        }).show());

        title = findViewById(R.id.title);
        cardTitle = findViewById(R.id.card_title);
        subtitle = findViewById(R.id.subtitle);
        indicator = findViewById(R.id.indicator);
        hint = findViewById(R.id.hint);
        modeToggle = findViewById(R.id.mode_toggle);
        openSettings = findViewById(R.id.open_settings);
        grantNotice = findViewById(R.id.grant_notice);
        feedback = findViewById(R.id.feedback);

        gradient = firstLayer(findViewById(R.id.screen));
        card = firstLayer(modeToggle);
        button = firstLayer(openSettings);
        modeToggle.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Switch.class.getName());
                info.setCheckable(true);
                info.setChecked(host.isActivated());
            }
        });
        modeToggle.setOnClickListener(view -> toggleMode());
        openSettings.setOnClickListener(view -> openDeveloperOptions());
    }

    private void configureWindow() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            int darkIcons = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(darkIcons, darkIcons);
        } else {
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            else getWindow().setNavigationBarColor(0x99000000);
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
        findViewById(R.id.content_scroll).setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets safe = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            } else {
                view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
    }

    private void pickPhoto() {
        try {
            startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*"),
                    PICK_PHOTO);
        } catch (ActivityNotFoundException ignored) {
            try {
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PICK_PHOTO);
            } catch (ActivityNotFoundException unavailable) {
                Toast.makeText(this, R.string.photo_error, Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PICK_PHOTO && result == RESULT_OK && data != null && data.getData() != null) {
            updatePhoto(data.getData(), false);
        }
    }

    private void updatePhoto(Uri source, boolean reset) {
        BackgroundPhoto.IO.execute(() -> {
            try {
                if (reset) photos.reset();
                Bitmap image = source == null ? photos.load() : photos.replace(source);
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    GlassLayout screen = findViewById(R.id.screen);
                    screen.setPhoto(image);
                    setPhotoContrast(screen, image != null);
                });
            } catch (IOException | RuntimeException failure) {
                runOnUiThread(() -> Toast.makeText(getApplicationContext(),
                        R.string.photo_error, Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void setPhotoContrast(View view, boolean enabled) {
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            float dp = getResources().getDisplayMetrics().density;
            text.setShadowLayer(enabled ? 1.5f * dp : 0, 0, 0, 0xFFFFFFFF);
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                setPhotoContrast(group.getChildAt(i), enabled);
            }
        }
    }

    private static GradientDrawable firstLayer(View view) {
        LayerDrawable layers = (LayerDrawable) view.getBackground().mutate();
        return (GradientDrawable) layers.getDrawable(0);
    }

    @Override
    protected void onStart() {
        super.onStart();
        try {
            getContentResolver().registerContentObserver(
                    Settings.Global.getUriFor(DEVELOPER_MODE), false, settingsObserver);
            observing = true;
        } catch (SecurityException ignored) {
            // Some devices restrict observers. Refresh on resume and before actions.
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onStop() {
        if (observing) {
            observing = false;
            getContentResolver().unregisterContentObserver(settingsObserver);
        }
        super.onStop();
    }

    private boolean canWriteSettings() {
        return checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private int readMode() {
        try {
            int value = Settings.Global.getInt(getContentResolver(), DEVELOPER_MODE, OFF);
            return value == ON || value == OFF ? value : UNKNOWN;
        } catch (SecurityException ignored) {
            return UNKNOWN;
        }
    }

    private int refresh() {
        int mode = readMode();
        boolean enabled = mode == ON;
        boolean granted = canWriteSettings();
        subtitle.setText(!granted ? R.string.missing_permission : mode == UNKNOWN
                ? R.string.mode_unknown : enabled ? R.string.active : R.string.inactive);
        modeToggle.setActivated(enabled);
        modeToggle.setEnabled(granted);
        indicator.setAlpha(granted ? 1f : .5f);
        indicator.setVisibility(mode == UNKNOWN ? View.INVISIBLE : View.VISIBLE);
        openSettings.setEnabled(enabled);
        grantNotice.setVisibility(granted ? View.GONE : View.VISIBLE);
        hint.setVisibility(mode == OFF ? View.VISIBLE : View.INVISIBLE);
        if (mode != displayed || mode == UNKNOWN) {
            animateMode(enabled ? 1f : 0f, displayed != UNKNOWN && mode != UNKNOWN);
            displayed = mode;
        }
        return mode;
    }

    private void animateMode(float target, boolean animate) {
        if (transition != null) transition.cancel();
        boolean animationsEnabled = Build.VERSION.SDK_INT >= 26
                ? ValueAnimator.areAnimatorsEnabled()
                : Settings.Global.getFloat(getContentResolver(),
                        Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0;
        if (!animate || !animationsEnabled) {
            applyProgress(target);
            return;
        }
        transition = ValueAnimator.ofFloat(progress, target);
        transition.setDuration(200);
        transition.addUpdateListener(animator -> applyProgress((float) animator.getAnimatedValue()));
        transition.start();
    }

    private void applyProgress(float t) {
        progress = t;
        indicator.setProgress(t);
        gradient.setColors(new int[]{mix(0xFFF2F4F7, 0xFFF0FAFF, t),
                mix(0xFFECEEF2, 0xFFE0F2FE, t), mix(0xFFDFE4EB, 0xFFBAE3FC, t)});
        title.setTextColor(mix(0xFF1F2937, 0xFF0C2D48, t));
        card.setColors(new int[]{mix(0x52FFFFFF, 0x590EA5E9, t),
                mix(0x33FFFFFF, 0x3838BDF8, t)});
        cardTitle.setTextColor(mix(0xFF111827, 0xFF062C49, t));
        subtitle.setTextColor(mix(0xFF303B4B, 0xFF093755, t));
        button.setColor(mix(0x40DDE1E7, 0x4D38BDF8, t));
        openSettings.setTextColor(mix(0xFF374151, 0xFF003A5C, t));
    }

    private void toggleMode() {
        feedback.setVisibility(View.GONE);
        int current = refresh();
        if (!canWriteSettings()) {
            grantNotice.announceForAccessibility(getString(R.string.grant_title));
            return;
        }
        if (current == UNKNOWN) {
            showFeedback(R.string.read_unavailable);
            return;
        }

        int requested = current == ON ? OFF : ON;
        boolean accepted;
        try {
            accepted = Settings.Global.putInt(getContentResolver(), DEVELOPER_MODE, requested);
        } catch (SecurityException | IllegalArgumentException ignored) {
            accepted = false;
        }

        if (!accepted) {
            showFeedback(R.string.write_rejected);
        } else if (refresh() != requested) {
            showFeedback(R.string.write_unverified);
        }
    }

    private void openDeveloperOptions() {
        feedback.setVisibility(View.GONE);
        if (refresh() != ON) {
            return;
        }
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
        } catch (ActivityNotFoundException | SecurityException ignored) {
            showFeedback(R.string.settings_unavailable);
        }
    }

    private void showFeedback(int message) {
        feedback.setText(message);
        feedback.setVisibility(View.VISIBLE);
    }
}
