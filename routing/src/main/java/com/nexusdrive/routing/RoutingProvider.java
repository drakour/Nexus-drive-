package com.nexusdrive.routing;

import com.nexusdrive.core.GeoPoint;
import com.nexusdrive.core.RoutePlan;

import java.io.IOException;

public interface RoutingProvider {
    RoutePlan route(GeoPoint origin, GeoPoint destination) throws IOException;
}
