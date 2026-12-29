package com.nexusdrive.system;

import android.app.ActivityManager;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Environment;
import android.os.StatFs;

import java.util.List;
import java.util.Locale;

public final class DeviceSnapshot {
    public final long availableRam;
    public final long availableStorage;
    public final int installedAppCount;
    public final int processorCount;
    public final int batteryPercent;

    private DeviceSnapshot(long ram, long storage, int appCount, int processors, int battery) {
        availableRam = ram;
        availableStorage = storage;
        installedAppCount = appCount;
        processorCount = processors;
        batteryPercent = battery;
    }

    public static DeviceSnapshot capture(Context context) {
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        ((ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE))
                .getMemoryInfo(memory);
        StatFs storage = new StatFs(Environment.getDataDirectory().getAbsolutePath());
        List<ApplicationInfo> applications =
                context.getPackageManager().getInstalledApplications(0);
        Intent battery = context.registerReceiver(null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int batteryPercent = -1;
        if (battery != null) {
            int level = battery.getIntExtra("level", -1);
            int scale = battery.getIntExtra("scale", -1);
            if (level >= 0 && scale > 0) {
                batteryPercent = Math.round(level * 100f / scale);
            }
        }
        return new DeviceSnapshot(memory.availMem, storage.getAvailableBytes(),
                applications.size(), Runtime.getRuntime().availableProcessors(),
                batteryPercent);
    }

    public String summary() {
        return String.format(Locale.US,
                "RAM free: %.1f GB\nStorage free: %.1f GB\nInstalled apps: %d\n"
                        + "Available CPU cores: %d\nBattery: %s",
                availableRam / 1073741824d, availableStorage / 1073741824d,
                installedAppCount, processorCount,
                batteryPercent < 0 ? "unavailable" : batteryPercent + "%");
    }
}
