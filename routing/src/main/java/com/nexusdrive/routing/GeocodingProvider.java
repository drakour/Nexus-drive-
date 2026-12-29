package com.nexusdrive.routing;

import com.nexusdrive.core.GeoPoint;

import java.io.IOException;
import java.util.List;

public interface GeocodingProvider {
    List<Place> search(String query) throws IOException;

    final class Place {
        public final String name;
        public final GeoPoint point;

        public Place(String name, GeoPoint point) {
            this.name = name;
            this.point = point;
        }
    }
}
