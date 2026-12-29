package com.nexusdrive.routing;

import com.nexusdrive.core.GeoPoint;
import com.nexusdrive.core.RoutePlan;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class OsrmRoutingProvider implements RoutingProvider {
    private final String baseUrl;

    public OsrmRoutingProvider() {
        this("https://router.project-osrm.org");
    }

    public OsrmRoutingProvider(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    @Override
    public RoutePlan route(GeoPoint origin, GeoPoint destination) throws IOException {
        String address = String.format(Locale.US,
                "%s/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson&steps=true",
                baseUrl, origin.longitude, origin.latitude,
                destination.longitude, destination.latitude);
        String response = request(address);
        try {
            JSONObject root = new JSONObject(response);
            JSONArray routes = root.getJSONArray("routes");
            if (routes.length() == 0) {
                throw new IOException("Routing provider found no route");
            }
            JSONObject route = routes.getJSONObject(0);
            JSONArray coordinates = route.getJSONObject("geometry").getJSONArray("coordinates");
            List<GeoPoint> points = new ArrayList<>(coordinates.length());
            for (int i = 0; i < coordinates.length(); i++) {
                JSONArray coordinate = coordinates.getJSONArray(i);
                points.add(new GeoPoint(coordinate.getDouble(1), coordinate.getDouble(0)));
            }
            List<String> instructions = new ArrayList<>();
            JSONArray legs = route.getJSONArray("legs");
            for (int legIndex = 0; legIndex < legs.length(); legIndex++) {
                JSONArray steps = legs.getJSONObject(legIndex).getJSONArray("steps");
                for (int stepIndex = 0; stepIndex < steps.length(); stepIndex++) {
                    JSONObject step = steps.getJSONObject(stepIndex);
                    JSONObject maneuver = step.getJSONObject("maneuver");
                    String instruction = frenchInstruction(
                            maneuver.optString("type", "continue"),
                            maneuver.optString("modifier", ""));
                    String road = step.optString("name", "");
                    if (!road.isEmpty()) {
                        instruction += " sur " + road;
                    }
                    instructions.add(instruction);
                }
            }
            return new RoutePlan(points, instructions,
                    route.getDouble("distance"), route.getDouble("duration"));
        } catch (JSONException exception) {
            throw new IOException("Routing provider returned invalid data", exception);
        }
    }

    private static String frenchInstruction(String type, String modifier) {
        if ("arrive".equals(type)) {
            return "Vous êtes arrivé";
        }
        if ("depart".equals(type)) {
            return "Démarrer";
        }
        if ("roundabout".equals(type) || "rotary".equals(type)) {
            return "Prendre le rond-point";
        }
        if ("merge".equals(type) || "on ramp".equals(type)) {
            return "Rejoindre";
        }
        if ("uturn".equals(modifier)) {
            return "Faire demi-tour";
        }
        if ("left".equals(modifier) || "sharp left".equals(modifier)
                || "slight left".equals(modifier)) {
            return "Tourner à gauche";
        }
        if ("right".equals(modifier) || "sharp right".equals(modifier)
                || "slight right".equals(modifier)) {
            return "Tourner à droite";
        }
        if ("straight".equals(modifier)) {
            return "Continuer tout droit";
        }
        return "Continuer";
    }

    private static String request(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("User-Agent", "NexusDriveUltimate/1.0");
        try {
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) {
                throw new IOException("Routing request failed with HTTP " + status);
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                StringBuilder body = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    body.append(line);
                }
                if (status < 200 || status >= 300) {
                    throw new IOException("Routing request failed with HTTP " + status);
                }
                return body.toString();
            }
        } finally {
            connection.disconnect();
        }
    }
}
