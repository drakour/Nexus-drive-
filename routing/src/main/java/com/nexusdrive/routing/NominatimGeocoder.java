package com.nexusdrive.routing;

import com.nexusdrive.core.GeoPoint;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class NominatimGeocoder implements GeocodingProvider {
    private static long nextAllowedRequestAt;
    private final String endpoint;

    public NominatimGeocoder() {
        this("https://nominatim.openstreetmap.org/search");
    }

    public NominatimGeocoder(String endpoint) {
        this.endpoint = endpoint;
    }

    @Override
    public List<Place> search(String query) throws IOException {
        if (query == null || query.trim().isEmpty()) {
            throw new IllegalArgumentException("Search text is required");
        }
        String encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name());
        String response = request(endpoint + "?format=jsonv2&limit=5&q=" + encoded);
        try {
            JSONArray results = new JSONArray(response);
            List<Place> places = new ArrayList<>();
            for (int i = 0; i < results.length(); i++) {
                JSONObject item = results.getJSONObject(i);
                places.add(new Place(item.getString("display_name"),
                        new GeoPoint(item.getDouble("lat"), item.getDouble("lon"))));
            }
            return places;
        } catch (JSONException exception) {
            throw new IOException("Geocoding provider returned invalid data", exception);
        }
    }

    private static String request(String address) throws IOException {
        throttlePublicService();
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("User-Agent", "NexusDriveUltimate/1.0 (Android head unit)");
        try {
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) {
                throw new IOException("Geocoding request failed with HTTP " + status);
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                StringBuilder body = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    body.append(line);
                }
                if (status < 200 || status >= 300) {
                    throw new IOException("Geocoding request failed with HTTP " + status);
                }
                return body.toString();
            }
        } finally {
            connection.disconnect();
        }
    }

    private static synchronized void throttlePublicService() throws IOException {
        long waitMillis = nextAllowedRequestAt - System.currentTimeMillis();
        nextAllowedRequestAt = Math.max(System.currentTimeMillis(), nextAllowedRequestAt) + 1100L;
        if (waitMillis <= 0) {
            return;
        }
        try {
            Thread.sleep(waitMillis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("Geocoding request was cancelled", exception);
        }
    }
}
