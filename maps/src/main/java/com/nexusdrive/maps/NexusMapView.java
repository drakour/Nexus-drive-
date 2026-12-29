package com.nexusdrive.maps;

import android.content.Context;
import android.os.Bundle;
import android.util.AttributeSet;
import android.widget.FrameLayout;

import com.nexusdrive.core.GeoPoint;
import com.nexusdrive.core.RoutePlan;

import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.MapLibre;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.CircleLayer;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.LineString;
import org.maplibre.geojson.Point;

import java.util.ArrayList;
import java.util.List;

public final class NexusMapView extends FrameLayout {
    private static final String STYLE_URL = "https://tiles.openfreemap.org/styles/liberty";
    private static final String ROUTE_SOURCE_ID = "nexus-route-source";
    private static final String ROUTE_LAYER_ID = "nexus-route-layer";
    private static final String POSITION_SOURCE_ID = "nexus-position-source";
    private static final String POSITION_LAYER_ID = "nexus-position-layer";
    private static final String DESTINATION_SOURCE_ID = "nexus-destination-source";
    private static final String DESTINATION_LAYER_ID = "nexus-destination-layer";
    private final MapView mapView;
    private MapLibreMap map;
    private boolean styleReady;
    private RoutePlan pendingRoute;
    private GeoPoint pendingPosition;

    public NexusMapView(Context context) {
        this(context, null, null);
    }

    public NexusMapView(Context context, AttributeSet attrs) {
        this(context, attrs, null);
    }

    public NexusMapView(Context context, Bundle savedState) {
        this(context, null, savedState);
    }

    private NexusMapView(Context context, AttributeSet attrs, Bundle savedState) {
        super(context, attrs);
        MapLibre.getInstance(context);
        mapView = new MapView(context);
        addView(mapView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        mapView.onCreate(savedState);
        mapView.getMapAsync(readyMap -> {
            map = readyMap;
            map.setStyle(STYLE_URL, style -> {
                style.addSource(new GeoJsonSource(ROUTE_SOURCE_ID));
                style.addSource(new GeoJsonSource(POSITION_SOURCE_ID));
                style.addSource(new GeoJsonSource(DESTINATION_SOURCE_ID));
                style.addLayer(new LineLayer(ROUTE_LAYER_ID, ROUTE_SOURCE_ID)
                        .withProperties(
                                PropertyFactory.lineColor("#D7B86A"),
                                PropertyFactory.lineWidth(5f)));
                style.addLayer(new CircleLayer(POSITION_LAYER_ID, POSITION_SOURCE_ID)
                        .withProperties(
                                PropertyFactory.circleColor("#D7B86A"),
                                PropertyFactory.circleRadius(7f),
                                PropertyFactory.circleStrokeColor("#111315"),
                                PropertyFactory.circleStrokeWidth(2f)));
                style.addLayer(new CircleLayer(DESTINATION_LAYER_ID, DESTINATION_SOURCE_ID)
                        .withProperties(
                                PropertyFactory.circleColor("#FFFFFF"),
                                PropertyFactory.circleRadius(6f),
                                PropertyFactory.circleStrokeColor("#D7B86A"),
                                PropertyFactory.circleStrokeWidth(2f)));
                styleReady = true;
                if (pendingPosition != null) {
                    updatePositionSource(pendingPosition);
                }
                if (pendingRoute != null) {
                    updateRouteSource(pendingRoute);
                    fitRoute(pendingRoute);
                }
            });
        });
    }

    public void showPosition(GeoPoint point) {
        pendingPosition = point;
        updatePositionSource(point);
        if (map == null) {
            return;
        }
        map.animateCamera(org.maplibre.android.camera.CameraUpdateFactory
                .newCameraPosition(new CameraPosition.Builder()
                        .target(new LatLng(point.latitude, point.longitude))
                        .zoom(14)
                        .build()), 350);
    }

    public void showRoute(RoutePlan route) {
        pendingRoute = route;
        updateRouteSource(route);
        if (route.geometry.isEmpty()) {
            return;
        }
        GeoPoint start = route.geometry.get(0);
        if (map != null) {
            LatLngBounds.Builder bounds = new LatLngBounds.Builder();
            for (GeoPoint point : route.geometry) {
                bounds.include(new LatLng(point.latitude, point.longitude));
            }
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(),
                    Math.round(32 * getResources().getDisplayMetrics().density)), 350);
        } else {
            showPosition(start);
        }
        GeoJsonSource destination = map == null || !styleReady || map.getStyle() == null
                ? null : map.getStyle().getSourceAs(DESTINATION_SOURCE_ID);
        if (destination != null) {
            GeoPoint end = route.geometry.get(route.geometry.size() - 1);
            destination.setGeoJson(Feature.fromGeometry(
                    Point.fromLngLat(end.longitude, end.latitude)));
        }
    }

    private void updateRouteSource(RoutePlan route) {
        if (map == null || !styleReady || map.getStyle() == null) {
            return;
        }
        GeoJsonSource source = map.getStyle().getSourceAs(ROUTE_SOURCE_ID);
        if (source == null) {
            return;
        }
        List<Point> points = new ArrayList<>(route.geometry.size());
        for (GeoPoint point : route.geometry) {
            points.add(Point.fromLngLat(point.longitude, point.latitude));
        }
        source.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(points)));
    }

    private void fitRoute(RoutePlan route) {
        if (map == null || route.geometry.size() < 2) {
            return;
        }
        LatLngBounds.Builder bounds = new LatLngBounds.Builder();
        for (GeoPoint point : route.geometry) {
            bounds.include(new LatLng(point.latitude, point.longitude));
        }
        map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(),
                Math.round(32 * getResources().getDisplayMetrics().density)), 350);
    }

    private void updatePositionSource(GeoPoint point) {
        if (map == null || !styleReady || map.getStyle() == null) {
            return;
        }
        GeoJsonSource source = map.getStyle().getSourceAs(POSITION_SOURCE_ID);
        if (source != null) {
            source.setGeoJson(Feature.fromGeometry(
                    Point.fromLngLat(point.longitude, point.latitude)));
        }
    }

    public void updatePosition(GeoPoint point) {
        pendingPosition = point;
        updatePositionSource(point);
    }

    public void clearRoute() {
        pendingRoute = null;
        if (map != null && styleReady && map.getStyle() != null) {
            GeoJsonSource source = map.getStyle().getSourceAs(ROUTE_SOURCE_ID);
            if (source != null) {
                source.setGeoJson(FeatureCollection.fromFeatures(new Feature[0]));
            }
            GeoJsonSource destination = map.getStyle().getSourceAs(DESTINATION_SOURCE_ID);
            if (destination != null) {
                destination.setGeoJson(FeatureCollection.fromFeatures(new Feature[0]));
            }
        }
    }

    public void onSaveInstanceState(Bundle outState) {
        mapView.onSaveInstanceState(outState);
    }

    public void onLowMemory() {
        mapView.onLowMemory();
    }

    public void onStart() {
        mapView.onStart();
    }

    public void onResume() {
        mapView.onResume();
    }

    public void onPause() {
        mapView.onPause();
    }

    public void onStop() {
        mapView.onStop();
    }

    public void onDestroy() {
        mapView.onDestroy();
        map = null;
        styleReady = false;
    }
}
