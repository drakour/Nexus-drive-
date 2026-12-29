package com.nexusdrive.navigation;

import android.content.Context;
import android.content.SharedPreferences;

import com.nexusdrive.routing.GeocodingProvider;
import com.nexusdrive.routing.NominatimGeocoder;
import com.nexusdrive.routing.OsrmRoutingProvider;
import com.nexusdrive.routing.RoutingProvider;

public final class NavigationProviders {
    public static final String DEFAULT_GEOCODER =
            "https://nominatim.openstreetmap.org/search";
    public static final String DEFAULT_ROUTER =
            "https://router.project-osrm.org";
    private static final String PREFERENCES = "nexus-drive-settings";
    public final GeocodingProvider geocoder;
    public final RoutingProvider router;

    public NavigationProviders(Context context) {
        SharedPreferences preferences =
                context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        String geocoderUrl = preferences.getString("geocoder_endpoint", DEFAULT_GEOCODER);
        String routerUrl = preferences.getString("routing_endpoint", DEFAULT_ROUTER);
        geocoder = new NominatimGeocoder(geocoderUrl);
        router = new OsrmRoutingProvider(routerUrl);
    }
}
