package com.devmode.toggle;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.graphics.Color;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private static final String DEVELOPER_MODE = Settings.Global.DEVELOPMENT_SETTINGS_ENABLED;
    private static final int OFF = 0;
    private static final int ON = 1;
    private static final int UNKNOWN = -1;

    private Button modeToggle;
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

        if (Build.VERSION.SDK_INT >= 35) {
            findViewById(R.id.screen).setOnApplyWindowInsetsListener((view, insets) -> {
                Insets safe = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        }

        modeToggle = findViewById(R.id.mode_toggle);
        openSettings = findViewById(R.id.open_settings);
        grantNotice = findViewById(R.id.grant_notice);
        feedback = findViewById(R.id.feedback);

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
        int stateLabel;
        if (enabled) {
            stateLabel = R.string.mode_on;
        } else if (mode == OFF) {
            stateLabel = R.string.mode_off;
        } else {
            stateLabel = R.string.mode_unknown;
        }
        String title = getString(R.string.developer_mode);
        SpannableString label = new SpannableString(title + "\n" + getString(stateLabel));
        int stateStart = title.length() + 1;
        label.setSpan(new RelativeSizeSpan(1.25f), stateStart, label.length(),
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        label.setSpan(new ForegroundColorSpan(enabled ? 0xFF9BEADB : Color.WHITE),
                stateStart, label.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        modeToggle.setText(label);
        modeToggle.setActivated(enabled);
        int indicator = enabled ? R.drawable.ic_switch_on : R.drawable.ic_switch_off;
        modeToggle.setCompoundDrawablesRelativeWithIntrinsicBounds(
                0, 0, mode == UNKNOWN ? 0 : indicator, 0);
        openSettings.setEnabled(enabled);
        grantNotice.setVisibility(canWriteSettings() ? View.GONE : View.VISIBLE);
        return mode;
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

        int actual = refresh();
        if (!accepted) {
            if (canWriteSettings()) {
                showFeedback(R.string.write_rejected);
            }
        } else if (actual != requested) {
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
