package com.nexusdrive.vehicle;

import android.content.Context;
import android.content.pm.ApplicationInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class VehicleBridge {
    private final Context context;

    public VehicleBridge(Context context) {
        this.context = context.getApplicationContext();
    }

    public List<String> discoverCandidates() {
        List<String> candidates = new ArrayList<>();
        for (ApplicationInfo app : context.getPackageManager().getInstalledApplications(0)) {
            String packageName = app.packageName.toLowerCase(Locale.ROOT);
            String label = String.valueOf(context.getPackageManager()
                    .getApplicationLabel(app));
            String normalizedLabel = label.toLowerCase(Locale.ROOT);
            if (packageName.contains("canbus") || packageName.contains("syu")
                    || packageName.contains("fyt") || packageName.contains("raise")
                    || packageName.contains("rzc") || normalizedLabel.contains("canbus")
                    || normalizedLabel.contains("car info")
                    || normalizedLabel.contains("vehicle")) {
                candidates.add(label + " [" + app.packageName + "]");
            }
        }
        Collections.sort(candidates);
        return candidates;
    }
}
