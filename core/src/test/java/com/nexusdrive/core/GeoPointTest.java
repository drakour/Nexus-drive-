package com.nexusdrive.core;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

public class GeoPointTest {
    @Test
    public void acceptsValidCoordinates() {
        GeoPoint point = new GeoPoint(48.8584, 2.2945);
        assertEquals(48.8584, point.latitude, 0.00001);
        assertEquals(2.2945, point.longitude, 0.00001);
    }

    @Test
    public void rejectsOutOfRangeLatitude() {
        try {
            new GeoPoint(91, 0);
            fail("Expected invalid latitude to be rejected");
        } catch (IllegalArgumentException expected) {
            assertEquals("Latitude must be between -90 and 90", expected.getMessage());
        }
    }

    @Test
    public void routeGeometryIsImmutableAndMustHaveAtLeastTwoPoints() {
        List<GeoPoint> geometry = new ArrayList<>(Arrays.asList(
                new GeoPoint(48.0, 2.0), new GeoPoint(49.0, 3.0)));
        RoutePlan route = new RoutePlan(geometry, Arrays.asList("Tourner à gauche"),
                1200, 180);
        geometry.clear();
        assertEquals(2, route.geometry.size());
        assertEquals(1, route.instructions.size());
        try {
            route.geometry.clear();
            fail("Expected route geometry to be immutable");
        } catch (UnsupportedOperationException expected) {
            assertEquals(2, route.geometry.size());
        }
    }

    @Test
    public void rejectsRouteWithoutEnoughPoints() {
        try {
            new RoutePlan(Arrays.asList(new GeoPoint(48.0, 2.0)),
                    0, 0);
            fail("Expected invalid route geometry to be rejected");
        } catch (IllegalArgumentException expected) {
            assertEquals("A route must contain at least two points", expected.getMessage());
        }
    }
}
