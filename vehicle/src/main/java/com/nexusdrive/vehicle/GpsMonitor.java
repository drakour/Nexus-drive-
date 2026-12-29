package com.nexusdrive.vehicle;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;

public final class GpsMonitor {
    public interface Listener {
        void onLocation(Location location);
        void onUnavailable(String reason);
    }

    private final Context context;
    private final LocationManager manager;
    private final LocationListener locationListener;
    private Listener listener;
    private boolean started;

    public GpsMonitor(Context context) {
        this.context = context.getApplicationContext();
        manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        locationListener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                if (GpsMonitor.this.listener != null) {
                    GpsMonitor.this.listener.onLocation(location);
                }
            }

            @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
            @Override public void onProviderEnabled(String provider) {}
            @Override public void onProviderDisabled(String provider) {
                if (GpsMonitor.this.listener != null) {
                    GpsMonitor.this.listener.onUnavailable("GPS provider is disabled.");
                }
            }
        };
    }

    public boolean isPermissionGranted() {
        return context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    public void start(Listener listener) {
        this.listener = listener;
        if (started) {
            return;
        }
        if (!isPermissionGranted()) {
            listener.onUnavailable("Location permission is not granted.");
            return;
        }
        try {
            if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                listener.onUnavailable("GPS provider is disabled.");
                return;
            }
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER,
                    1000L, 2f, locationListener, Looper.getMainLooper());
            started = true;
            Location last = manager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (last != null) {
                listener.onLocation(last);
            }
        } catch (SecurityException exception) {
            listener.onUnavailable("Location permission was revoked.");
        }
    }

    public void stop() {
        if (started) {
            manager.removeUpdates(locationListener);
            started = false;
        }
        listener = null;
    }
}
