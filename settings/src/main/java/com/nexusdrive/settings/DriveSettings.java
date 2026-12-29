package com.nexusdrive.settings;

import android.content.Context;
import android.content.SharedPreferences;

public final class DriveSettings {
    private static final String FILE_NAME = "nexus-drive-settings";
    private static final String CLOCK_ENABLED = "clock_enabled";
    private static final String SPEED_WIDGET_ENABLED = "speed_widget_enabled";
    private final SharedPreferences preferences;

    public DriveSettings(Context context) {
        preferences = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE);
    }

    public boolean isClockEnabled() {
        return preferences.getBoolean(CLOCK_ENABLED, true);
    }

    public void setClockEnabled(boolean enabled) {
        preferences.edit().putBoolean(CLOCK_ENABLED, enabled).apply();
    }

    public boolean isSpeedWidgetEnabled() {
        return preferences.getBoolean(SPEED_WIDGET_ENABLED, true);
    }

    public void setSpeedWidgetEnabled(boolean enabled) {
        preferences.edit().putBoolean(SPEED_WIDGET_ENABLED, enabled).apply();
    }
}
