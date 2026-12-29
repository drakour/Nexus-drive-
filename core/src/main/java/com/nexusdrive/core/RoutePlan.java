package com.nexusdrive.core;

import java.util.Collections;
import java.util.ArrayList;
import java.util.List;

public final class RoutePlan {
    public final List<GeoPoint> geometry;
    public final List<String> instructions;
    public final double distanceMeters;
    public final double durationSeconds;

    public RoutePlan(List<GeoPoint> geometry, double distanceMeters, double durationSeconds) {
        this(geometry, Collections.emptyList(), distanceMeters, durationSeconds);
    }

    public RoutePlan(List<GeoPoint> geometry, List<String> instructions,
                     double distanceMeters, double durationSeconds) {
        if (geometry == null || geometry.size() < 2) {
            throw new IllegalArgumentException("A route must contain at least two points");
        }
        if (distanceMeters < 0 || durationSeconds < 0
                || Double.isNaN(distanceMeters) || Double.isNaN(durationSeconds)) {
            throw new IllegalArgumentException("Route estimates must be non-negative");
        }
        this.geometry = Collections.unmodifiableList(new ArrayList<>(geometry));
        this.instructions = Collections.unmodifiableList(new ArrayList<>(instructions));
        this.distanceMeters = distanceMeters;
        this.durationSeconds = durationSeconds;
    }
}
