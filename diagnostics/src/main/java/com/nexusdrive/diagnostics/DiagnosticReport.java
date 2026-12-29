package com.nexusdrive.diagnostics;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;

import com.nexusdrive.vehicle.VehicleStatus;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

public final class DiagnosticReport {
    private DiagnosticReport() {}

    public static String collect(Context context) {
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        ActivityManager activityManager =
                (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        activityManager.getMemoryInfo(memory);

        StatFs storage = new StatFs(Environment.getDataDirectory().getAbsolutePath());
        long availableBytes = storage.getAvailableBytes();
        VehicleStatus vehicle = new VehicleStatus();

        return String.format(Locale.US,
                "NEXUS DRIVE diagnostic report%nGenerated: %s%nDevice: %s %s%n"
                        + "Android: %s (API %d)%nABIs: %s%nRAM available: %s%n"
                        + "Storage available: %s%nCAN: %s%n",
                DateFormat.getDateTimeInstance().format(new Date()),
                Build.MANUFACTURER, Build.MODEL, Build.VERSION.RELEASE,
                Build.VERSION.SDK_INT, joinAbis(),
                formatBytes(memory.availMem), formatBytes(availableBytes),
                vehicle.getCanBus().getStatusMessage());
    }

    private static String joinAbis() {
        StringBuilder value = new StringBuilder();
        for (String abi : Build.SUPPORTED_ABIS) {
            if (value.length() > 0) {
                value.append(", ");
            }
            value.append(abi);
        }
        return value.toString();
    }

    private static String formatBytes(long bytes) {
        return String.format(Locale.US, "%.1f GB", bytes / (1024d * 1024d * 1024d));
    }
}
