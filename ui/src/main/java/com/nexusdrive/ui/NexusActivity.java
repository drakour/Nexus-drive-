package com.nexusdrive.ui;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.nexusdrive.audio.DeezerBridge;
import com.nexusdrive.core.GeoPoint;
import com.nexusdrive.core.RoutePlan;
import com.nexusdrive.diagnostics.DiagnosticReport;
import com.nexusdrive.maps.NexusMapView;
import com.nexusdrive.navigation.NavigationProviders;
import com.nexusdrive.routing.GeocodingProvider;
import com.nexusdrive.system.DeviceSnapshot;
import com.nexusdrive.system.ConnectivityStatus;
import com.nexusdrive.settings.DriveSettings;
import com.nexusdrive.vehicle.GpsMonitor;
import com.nexusdrive.vehicle.VehicleBridge;
import com.nexusdrive.vehicle.VehicleStatus;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public final class NexusActivity extends Activity {
    private static final int REQUEST_LOCATION = 17;
    private static final int BACKGROUND = Color.rgb(15, 17, 19);
    private static final int PANEL = Color.rgb(29, 32, 35);
    private static final int GOLD = Color.rgb(215, 184, 106);
    private static final int WHITE = Color.rgb(242, 240, 234);
    private static final int MUTED = Color.rgb(158, 160, 160);
    private static final String[] PAGES = {
            "HOME", "NAV", "AUDIO", "APPS", "VEHICLE", "SYSTEM", "SETTINGS"
    };
    private static final String[] PAGE_LABELS = {
            "ACCUEIL", "NAV", "AUDIO", "APPS", "VÉHICULE", "SYSTÈME", "RÉGLAGES"
    };

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicInteger navigationRequestId = new AtomicInteger();
    private final Runnable statusTick = new Runnable() {
        @Override
        public void run() {
            if (destroyed || !activityResumed) {
                return;
            }
            refreshLiveStatus();
            mainHandler.postDelayed(this, 2500L);
        }
    };
    private LinearLayout root;
    private LinearLayout content;
    private LinearLayout navigationBar;
    private TextView clockView;
    private TextView dateView;
    private TextView speedView;
    private View speedPanelView;
    private TextView gpsStatusView;
    private TextView navStatusView;
    private TextView navSpeedView;
    private TextView deezerTitleView;
    private TextView deezerArtistView;
    private TextView deezerStatusView;
    private TextView deezerPreviousButton;
    private TextView deezerToggleButton;
    private TextView deezerNextButton;
    private TextView networkStatusView;
    private TextView bluetoothStatusView;
    private ImageView deezerArtworkView;
    private Bitmap displayedArtwork;
    private String displayedArtworkTrack;
    private TextView routeSummaryView;
    private TextView routeStepsView;
    private EditText destinationInput;
    private NexusMapView mapView;
    private GpsMonitor gpsMonitor;
    private DriveSettings driveSettings;
    private NavigationProviders navigationProviders;
    private VehicleBridge vehicleBridge;
    private Location currentLocation;
    private RoutePlan currentRoute;
    private GeocodingProvider.Place currentDestination;
    private String currentPage = "HOME";
    private boolean activityStarted;
    private boolean activityResumed;
    private boolean mapStarted;
    private boolean mapResumed;
    private boolean locationPrompted;
    private boolean destroyed;
    private TextToSpeech textToSpeech;
    private boolean ttsReady;

    private final GpsMonitor.Listener gpsListener = new GpsMonitor.Listener() {
        @Override
        public void onLocation(Location location) {
            currentLocation = location;
            updateGpsViews();
            if ("NAV".equals(currentPage) && mapView != null) {
                mapView.updatePosition(new GeoPoint(location.getLatitude(), location.getLongitude()));
            }
        }

        @Override
        public void onUnavailable(String reason) {
            currentLocation = null;
            updateGpsViews();
            if (navStatusView != null && "NAV".equals(currentPage)) {
                navStatusView.setText(reason);
            }
        }
    };

    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            if (destroyed || !activityResumed) {
                return;
            }
            updateClock();
            updateGpsViews();
            mainHandler.postDelayed(this, 1000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        driveSettings = new DriveSettings(this);
        gpsMonitor = new GpsMonitor(this);
        navigationProviders = new NavigationProviders(this);
        textToSpeech = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int languageStatus = textToSpeech.setLanguage(Locale.FRENCH);
                ttsReady = languageStatus != TextToSpeech.LANG_MISSING_DATA
                        && languageStatus != TextToSpeech.LANG_NOT_SUPPORTED;
            }
        });
        vehicleBridge = new VehicleBridge(this);
        buildShell();
        renderPage("HOME", savedInstanceState);
        mainHandler.post(clockTick);
    }

    @Override
    protected void onStart() {
        super.onStart();
        activityStarted = true;
        syncMapLifecycle();
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
        syncMapLifecycle();
        refreshLiveStatus();
        mainHandler.removeCallbacks(statusTick);
        mainHandler.postDelayed(statusTick, 2500L);
        mainHandler.removeCallbacks(clockTick);
        mainHandler.post(clockTick);
        ensureGpsForCurrentPage();
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        mainHandler.removeCallbacks(statusTick);
        mainHandler.removeCallbacks(clockTick);
        syncMapLifecycle();
        stopGps();
        super.onPause();
    }

    @Override
    protected void onStop() {
        activityStarted = false;
        syncMapLifecycle();
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (mapView != null) {
            mapView.onSaveInstanceState(outState);
        }
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (mapView != null) {
            mapView.onLowMemory();
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        navigationRequestId.incrementAndGet();
        mainHandler.removeCallbacksAndMessages(null);
        displayedArtwork = null;
        if (deezerArtworkView != null) {
            deezerArtworkView.setImageDrawable(null);
        }
        stopGps();
        worker.shutdownNow();
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
        }
        if (mapView != null) {
            if (mapResumed) {
                mapView.onPause();
                mapResumed = false;
            }
            if (mapStarted) {
                mapView.onStop();
                mapStarted = false;
            }
            mapView.onDestroy();
        }
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_LOCATION) {
            if (gpsMonitor.isPermissionGranted()) {
                ensureGpsForCurrentPage();
            } else {
                toast("La position GPS nécessite l'autorisation de localisation.");
                updateGpsViews();
            }
        }
    }

    private void buildShell() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BACKGROUND);
        root.setPadding(dp(22), dp(8), dp(22), dp(6));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = label("NEXUS DRIVE", 18, GOLD, true);
        header.addView(brand, new LinearLayout.LayoutParams(0, dp(48), 1f));
        dateView = label("", 11, MUTED, false);
        dateView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        header.addView(dateView, new LinearLayout.LayoutParams(dp(210), dp(24)));
        clockView = label("", 19, WHITE, true);
        clockView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        header.addView(clockView, new LinearLayout.LayoutParams(dp(100), dp(30)));
        root.addView(header);

        View divider = new View(this);
        divider.setBackgroundColor(Color.rgb(54, 54, 52));
        root.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(12), 0, dp(8));
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        navigationBar = new LinearLayout(this);
        navigationBar.setGravity(Gravity.CENTER);
        root.addView(navigationBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));
        setContentView(root);
        updateClock();
    }

    private void renderPage(String page, Bundle savedState) {
        if (!"NAV".equals(page)) {
            deactivateMap();
        }
        currentPage = page;
        content.removeAllViews();
        switch (page) {
            case "HOME":
                renderHome();
                break;
            case "NAV":
                renderNavigation(savedState);
                break;
            case "AUDIO":
                renderAudio();
                break;
            case "APPS":
                renderApps();
                break;
            case "VEHICLE":
                renderVehicle();
                break;
            case "SYSTEM":
                renderSystem();
                break;
            case "SETTINGS":
                renderSettings();
                break;
            default:
                renderHome();
                break;
        }
        renderNavigationBar();
        ensureGpsForCurrentPage();
    }

    private void renderNavigationBar() {
        navigationBar.removeAllViews();
        for (int index = 0; index < PAGES.length; index++) {
            final String page = PAGES[index];
            TextView tab = label(PAGE_LABELS[index], 10,
                    page.equals(currentPage) ? GOLD : MUTED, page.equals(currentPage));
            tab.setGravity(Gravity.CENTER);
            tab.setBackgroundColor(page.equals(currentPage)
                    ? Color.rgb(41, 39, 33) : Color.TRANSPARENT);
            tab.setOnClickListener(view -> renderPage(page, null));
            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(0, dp(48), 1f);
            params.setMargins(dp(3), 0, dp(3), 0);
            navigationBar.addView(tab, params);
        }
    }

    private void renderHome() {
        LinearLayout intro = new LinearLayout(this);
        intro.setGravity(Gravity.CENTER_VERTICAL);
        intro.addView(label("COCKPIT", 21, WHITE, true),
                new LinearLayout.LayoutParams(0, dp(38), 1f));
        intro.addView(label("PEUGEOT 308 T7  •  MÉTÉO NON CONFIGURÉE",
                10, MUTED, false));
        content.addView(intro);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout speedPanel = panel();
        speedPanelView = speedPanel;
        speedPanel.setGravity(Gravity.CENTER);
        speedPanel.setOrientation(LinearLayout.VERTICAL);
        speedView = label("--", 62, WHITE, true);
        speedView.setGravity(Gravity.CENTER);
        speedPanel.addView(speedView);
        TextView unit = label("KM/H  •  GPS", 11, GOLD, true);
        unit.setGravity(Gravity.CENTER);
        speedPanel.addView(unit);
        gpsStatusView = label("EN ATTENTE DU GPS", 10, MUTED, false);
        gpsStatusView.setGravity(Gravity.CENTER);
        speedPanel.addView(gpsStatusView);
        LinearLayout.LayoutParams speedParams = new LinearLayout.LayoutParams(0, dp(180), 0.9f);
        row.addView(speedPanel, speedParams);

        LinearLayout infoColumn = new LinearLayout(this);
        infoColumn.setOrientation(LinearLayout.VERTICAL);
        infoColumn.setPadding(dp(12), 0, 0, 0);
        infoColumn.addView(infoCard("NAVIGATION", "Carte et itinéraire dans l'onglet NAV"));
        infoColumn.addView(infoCard("MÉDIA", "Deezer • commandes dans le cockpit"));
        infoColumn.addView(infoCard("VÉHICULE", new VehicleStatus().getCanBus().getStatusMessage()));
        row.addView(infoColumn, new LinearLayout.LayoutParams(0, dp(180), 1.1f));
        content.addView(row, verticalMargin(0, 0, 12));

        content.addView(deezerWidget(), verticalMargin(0, 0, 7));
        content.addView(connectivityWidget(), verticalMargin(0, 0, 10));

        TextView shortcutsTitle = label("RACCOURCIS", 10, GOLD, true);
        content.addView(shortcutsTitle, verticalMargin(0, 0, 7));
        LinearLayout shortcuts = new LinearLayout(this);
        shortcuts.addView(shortcut("NAVIGATION", "NEXUS NAV", () -> renderPage("NAV", null)), weight());
        shortcuts.addView(shortcut("AUDIO", "Commandes média", () -> renderPage("AUDIO", null)), weightedMargin());
        shortcuts.addView(shortcut("WAZE", "Application externe", () -> launchPackage("com.waze")), weightedMargin());
        shortcuts.addView(shortcut("APPLICATIONS", "Toutes les apps", () -> renderPage("APPS", null)), weightedMargin());
        content.addView(shortcuts);
        if (!gpsMonitor.isPermissionGranted()) {
            content.addView(action("AUTORISER LA LOCALISATION GPS",
                    this::requestGpsPermission), verticalMargin(0, 0, 8));
        }
        updateDeezerUi();
        updateConnectivityUi();
    }

    private void renderNavigation(Bundle savedState) {
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(label("NEXUS NAV", 19, WHITE, true),
                new LinearLayout.LayoutParams(0, dp(38), 1f));
        navSpeedView = label("-- km/h • GPS", 12, GOLD, true);
        titleRow.addView(navSpeedView,
                new LinearLayout.LayoutParams(dp(135), dp(32)));
        TextView gpsButton = action("RECENTRER", this::recenterMap);
        titleRow.addView(gpsButton, new LinearLayout.LayoutParams(dp(120), dp(44)));
        content.addView(titleRow, verticalMargin(0, 0, 7));

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        destinationInput = new EditText(this);
        destinationInput.setSingleLine(true);
        destinationInput.setTextColor(WHITE);
        destinationInput.setHintTextColor(MUTED);
        destinationInput.setHint("Adresse ou destination");
        destinationInput.setTextSize(15);
        destinationInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        destinationInput.setPadding(dp(12), 0, dp(12), 0);
        destinationInput.setBackgroundColor(PANEL);
        searchRow.addView(destinationInput,
                new LinearLayout.LayoutParams(0, dp(48), 1f));
        TextView searchButton = action("RECHERCHER", this::searchDestination);
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(dp(150), dp(48));
        searchParams.leftMargin = dp(8);
        searchRow.addView(searchButton, searchParams);
        content.addView(searchRow, verticalMargin(0, 0, 8));

        LinearLayout mapAndSummary = new LinearLayout(this);
        mapAndSummary.setOrientation(LinearLayout.HORIZONTAL);
        if (mapView == null) {
            mapView = new NexusMapView(this, savedState);
        }
        if (mapView.getParent() != null) {
            ((ViewGroup) mapView.getParent()).removeView(mapView);
        }
        mapAndSummary.addView(mapView,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.8f));

        LinearLayout summary = panel();
        summary.setOrientation(LinearLayout.VERTICAL);
        summary.setPadding(dp(15), dp(12), dp(15), dp(12));
        LinearLayout.LayoutParams summaryParams =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        summaryParams.leftMargin = dp(10);
        mapAndSummary.addView(summary, summaryParams);

        navStatusView = label("© OpenStreetMap contributors • connexion requise", 11, MUTED, false);
        summary.addView(navStatusView, verticalMargin(0, 0, 9));
        routeSummaryView = label("Aucun itinéraire", 16, GOLD, true);
        summary.addView(routeSummaryView, verticalMargin(0, 0, 8));
        routeStepsView = label("Cherchez une destination pour calculer un itinéraire.", 12, WHITE, false);
        routeStepsView.setGravity(Gravity.TOP);
        ScrollView stepsScroll = new ScrollView(this);
        stepsScroll.addView(routeStepsView);
        summary.addView(stepsScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout actions = new LinearLayout(this);
        actions.addView(action("RECALCULER", this::recalculateRoute), weight());
        actions.addView(action("AJOUTER FAVORI", this::saveFavorite), weightedMargin());
        actions.addView(action("FAVORIS", this::showFavorites), weightedMargin());
        actions.addView(action("RÉCENTES", this::showRecentDestinations), weightedMargin());
        actions.addView(action("EFFACER", this::clearRoute), weightedMargin());
        summary.addView(actions, verticalMargin(0, 7, 0));
        content.addView(mapAndSummary, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        if (currentRoute != null) {
            showRouteSummary(currentRoute, currentDestination);
        }
        syncMapLifecycle();
        if (gpsMonitor.isPermissionGranted() && currentLocation != null) {
            mapView.updatePosition(toGeoPoint(currentLocation));
        }
    }

    private void renderAudio() {
        content.addView(label("AUDIO", 22, WHITE, true), verticalMargin(0, 0, 12));
        LinearLayout player = panel();
        player.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams artParams = new LinearLayout.LayoutParams(dp(160), dp(160));
        deezerArtworkView = new ImageView(this);
        deezerArtworkView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        deezerArtworkView.setImageResource(android.R.drawable.ic_media_play);
        player.addView(deezerArtworkView, artParams);
        LinearLayout trackInfo = new LinearLayout(this);
        trackInfo.setOrientation(LinearLayout.VERTICAL);
        trackInfo.setPadding(dp(18), 0, dp(18), 0);
        deezerTitleView = label("Aucune musique détectée", 22, WHITE, true);
        deezerArtistView = label("Lancez Deezer pour commencer", 16, MUTED, false);
        deezerStatusView = label("", 12, GOLD, false);
        trackInfo.addView(deezerTitleView, verticalMargin(0, 7, 0));
        trackInfo.addView(deezerArtistView, verticalMargin(0, 7, 0));
        trackInfo.addView(deezerStatusView);
        player.addView(trackInfo, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        content.addView(player, verticalMargin(0, 0, 12));
        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        deezerPreviousButton = action("PRÉCÉDENT", () -> mediaControl(0));
        deezerToggleButton = action("LECTURE / PAUSE", () -> mediaControl(1));
        deezerNextButton = action("SUIVANT", () -> mediaControl(2));
        controls.addView(deezerPreviousButton, new LinearLayout.LayoutParams(0, dp(58), 1f));
        controls.addView(deezerToggleButton, weightedMargin());
        controls.addView(deezerNextButton, weightedMargin());
        content.addView(controls, verticalMargin(0, 0, 12));
        content.addView(infoCard("SESSION DEEZER",
                "Les métadonnées et commandes ne sont disponibles que si Deezer publie une session multimédia compatible."));
        content.addView(action("OUVRIR DEEZER", this::launchDeezer),
                verticalMargin(0, 8, 0));
        content.addView(action("AUTORISER L'ACCÈS AUX NOTIFICATIONS",
                () -> openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)),
                verticalMargin(0, 10, 0));
        content.addView(infoCard("COMPATIBILITÉ",
                "R-Link / CarPlay reste une application séparée. Aucun flux propriétaire n'est décodé."));
        updateDeezerUi();
    }

    private void renderApps() {
        content.addView(label("APPLICATIONS INSTALLÉES", 22, WHITE, true),
                verticalMargin(0, 0, 8));
        content.addView(label("Touchez une application pour l'ouvrir.", 11, MUTED, false),
                verticalMargin(0, 0, 8));
        LinearLayout knownApps = new LinearLayout(this);
        knownApps.addView(shortcut("WAZE", "Vérifier et ouvrir", () -> launchPackage("com.waze")), weight());
        knownApps.addView(shortcut("iGO", "Recherche locale", () -> launchByName("igo")), weightedMargin());
        knownApps.addView(shortcut("AIRLINK / R-LINK", "Recherche locale",
                () -> launchByAnyName("airlink", "rlink", "carplay")), weightedMargin());
        content.addView(knownApps, verticalMargin(0, 0, 8));
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        content.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        worker.execute(() -> {
            List<ApplicationInfo> apps = launchableApps();
            mainHandler.post(() -> {
                if (destroyed || !"APPS".equals(currentPage)) {
                    return;
                }
                for (ApplicationInfo app : apps) {
                    String name = String.valueOf(getPackageManager().getApplicationLabel(app));
                    TextView item = action(name, () -> launchPackage(app.packageName));
                    item.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
                    list.addView(item, verticalMargin(0, 0, 5));
                }
                if (apps.isEmpty()) {
                    list.addView(infoCard("AUCUNE APPLICATION", "Aucune application lançable détectée."));
                }
            });
        });
    }

    private void renderVehicle() {
        content.addView(label("VÉHICULE", 22, WHITE, true), verticalMargin(0, 0, 8));
        View speed = infoCard("VITESSE GPS", gpsDescription());
        content.addView(speed, verticalMargin(0, 0, 7));
        View gps = infoCard("POSITION", positionDescription());
        content.addView(gps, verticalMargin(0, 0, 7));
        content.addView(infoCard("CAN / ECU", new VehicleStatus().getCanBus().getStatusMessage()),
                verticalMargin(0, 0, 7));
        content.addView(action("RECHERCHER LES APPLICATIONS VÉHICULE",
                this::showVehicleCandidates), verticalMargin(0, 0, 8));
        if (!gpsMonitor.isPermissionGranted()) {
            content.addView(action("AUTORISER LE GPS", this::requestGpsPermission),
                    verticalMargin(0, 0, 8));
        }
        content.addView(infoCard("DONNÉES NON DISPONIBLES",
                "Aucun régime moteur, carburant ou température n'est affiché sans adaptateur validé."));
    }

    private void renderSystem() {
        content.addView(label("SYSTÈME & DIAGNOSTICS", 22, WHITE, true),
                verticalMargin(0, 0, 8));
        content.addView(infoCard("APPAREIL", android.os.Build.MANUFACTURER + " "
                + android.os.Build.MODEL + " • Android " + android.os.Build.VERSION.RELEASE
                + " / API " + android.os.Build.VERSION.SDK_INT));
        content.addView(infoCard("ÉTAT", "Diagnostic de RAM, stockage et applications chargé à la demande."));
        content.addView(connectivityWidget(), verticalMargin(0, 8, 0));
        content.addView(action("PARAMÈTRES WI-FI", () -> openSettings(Settings.ACTION_WIFI_SETTINGS)),
                verticalMargin(0, 7, 0));
        content.addView(action("PARAMÈTRES BLUETOOTH",
                () -> openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)),
                verticalMargin(0, 7, 0));
        content.addView(action("ANALYSER ET PARTAGER LE RAPPORT", this::exportDiagnostic),
                verticalMargin(0, 8, 0));
        content.addView(infoCard("LIMITES", "Une application ordinaire ne peut pas contrôler les fonctions système protégées."));
    }

    private void renderSettings() {
        content.addView(label("RÉGLAGES", 22, WHITE, true), verticalMargin(0, 0, 8));
        addSetting("Widget vitesse GPS", driveSettings.isSpeedWidgetEnabled(),
                (button, checked) -> driveSettings.setSpeedWidgetEnabled(checked));
        addSetting("Horloge du cockpit", driveSettings.isClockEnabled(),
                (button, checked) -> driveSettings.setClockEnabled(checked));
        content.addView(infoCard("CARTE", "MapLibre + OpenFreeMap, tuiles OpenStreetMap. Nécessite Internet; hors-ligne non configuré."),
                verticalMargin(0, 0, 8));
        content.addView(infoCard("ITINÉRAIRE / GÉOCODAGE",
                "Nominatim/OSRM publics sont des services best-effort, pas de production. Utilisez HTTPS et configurez un endpoint compatible ci-dessous. Des destinations sont transmises à ces services."),
                verticalMargin(0, 0, 8));
        EditText geocoderEndpoint = endpointInput("URL de recherche geocoding",
                driveSettingsPreferences().getString("geocoder_endpoint",
                        NavigationProviders.DEFAULT_GEOCODER));
        content.addView(geocoderEndpoint, verticalMargin(0, 0, 7));
        EditText routingEndpoint = endpointInput("URL de base du routage",
                driveSettingsPreferences().getString("routing_endpoint",
                        NavigationProviders.DEFAULT_ROUTER));
        content.addView(routingEndpoint, verticalMargin(0, 0, 7));
        content.addView(action("ENREGISTRER LES FOURNISSEURS",
                () -> saveProviderEndpoints(geocoderEndpoint, routingEndpoint)),
                verticalMargin(0, 0, 8));
        content.addView(action("PARAMÈTRES WI-FI",
                () -> openSettings(Settings.ACTION_WIFI_SETTINGS)),
                verticalMargin(0, 0, 7));
        content.addView(action("PARAMÈTRES BLUETOOTH",
                () -> openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)),
                verticalMargin(0, 0, 8));
        content.addView(action("CHOISIR COMME ÉCRAN D'ACCUEIL",
                this::openHomeSettings), verticalMargin(0, 0, 8));
        content.addView(infoCard("AUTORADIO",
                "Le choix du launcher par défaut est toujours confirmé par Android; NEXUS DRIVE ne remplace pas l'écran d'accueil sans action utilisateur."));
    }

    private void addSetting(String title, boolean checked,
                            android.widget.CompoundButton.OnCheckedChangeListener listener) {
        android.widget.Switch toggle = new android.widget.Switch(this);
        toggle.setText(title);
        toggle.setTextColor(WHITE);
        toggle.setTextSize(14);
        toggle.setPadding(dp(12), dp(8), dp(12), dp(8));
        toggle.setChecked(checked);
        toggle.setOnCheckedChangeListener(listener);
        toggle.setBackgroundColor(PANEL);
        content.addView(toggle, verticalMargin(0, 0, 8));
    }

    private EditText endpointInput(String hint, String value) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(value);
        input.setHint(hint);
        input.setTextColor(WHITE);
        input.setHintTextColor(MUTED);
        input.setTextSize(12);
        input.setPadding(dp(12), dp(4), dp(12), dp(4));
        input.setBackgroundColor(PANEL);
        return input;
    }

    private void saveProviderEndpoints(EditText geocoderInput, EditText routerInput) {
        String geocoder = geocoderInput.getText().toString().trim();
        String router = routerInput.getText().toString().trim();
        if (!geocoder.startsWith("https://") || !router.startsWith("https://")) {
            toast("Les fournisseurs doivent utiliser une URL HTTPS.");
            return;
        }
        driveSettingsPreferences().edit()
                .putString("geocoder_endpoint", geocoder)
                .putString("routing_endpoint", router)
                .apply();
        navigationProviders = new NavigationProviders(this);
        toast("Fournisseurs enregistrés. Ils seront utilisés au prochain calcul.");
    }

    private void searchDestination() {
        String query = destinationInput == null ? "" : destinationInput.getText().toString().trim();
        if (query.length() < 3) {
            toast("Entrez au moins trois caractères.");
            return;
        }
        if (!hasFreshLocation()) {
            toast("Position GPS absente ou périmée.");
            return;
        }
        final int requestId = navigationRequestId.incrementAndGet();
        navStatusView.setText("Recherche de l'adresse…");
        worker.execute(() -> {
            try {
                List<GeocodingProvider.Place> places = navigationProviders.geocoder.search(query);
                mainHandler.post(() -> {
                    if (destroyed || requestId != navigationRequestId.get()
                            || !"NAV".equals(currentPage)) {
                        return;
                    }
                    if (places.isEmpty()) {
                        navStatusView.setText("Aucun résultat pour cette adresse.");
                        return;
                    }
                    String[] labels = new String[places.size()];
                    for (int i = 0; i < places.size(); i++) {
                        labels[i] = places.get(i).name;
                    }
                    new AlertDialog.Builder(this)
                            .setTitle("Choisir une destination")
                            .setItems(labels, (dialog, index) -> calculateRoute(places.get(index)))
                            .setNegativeButton("Annuler", null)
                            .show();
                });
            } catch (Exception exception) {
                showNavigationError(requestId, "Recherche impossible", exception);
            }
        });
    }

    private void calculateRoute(GeocodingProvider.Place destination) {
        if (!hasFreshLocation()) {
            toast("Position GPS absente ou périmée.");
            return;
        }
        final int requestId = navigationRequestId.incrementAndGet();
        final GeoPoint origin = toGeoPoint(currentLocation);
        navStatusView.setText("Calcul de l'itinéraire…");
        worker.execute(() -> {
            try {
                RoutePlan route = navigationProviders.router.route(origin, destination.point);
                mainHandler.post(() -> {
                    if (destroyed || requestId != navigationRequestId.get()
                            || !"NAV".equals(currentPage)) {
                        return;
                    }
                    currentRoute = route;
                    currentDestination = destination;
                    if (mapView != null) {
                        mapView.showRoute(route);
                    }
                    rememberDestination(destination.name);
                    showRouteSummary(route, destination);
                    speakRouteSummary(route);
                });
            } catch (Exception exception) {
                showNavigationError(requestId, "Calcul d'itinéraire impossible", exception);
            }
        });
    }

    private void showRouteSummary(RoutePlan route, GeocodingProvider.Place destination) {
        double kilometers = route.distanceMeters / 1000d;
        long minutes = Math.round(route.durationSeconds / 60d);
        long arrivalMillis = System.currentTimeMillis() + (long) (route.durationSeconds * 1000d);
        String arrival = new SimpleDateFormat("HH:mm", Locale.getDefault())
                .format(new Date(arrivalMillis));
        routeSummaryView.setText(String.format(Locale.getDefault(),
                "%.1f km • %d min • arrivée %s", kilometers, minutes, arrival));
        StringBuilder steps = new StringBuilder();
        if (destination != null) {
            steps.append("DESTINATION\n").append(destination.name).append("\n\n");
        }
        if (route.instructions.isEmpty()) {
            steps.append("Étapes détaillées indisponibles.");
        } else {
            int count = Math.min(route.instructions.size(), 12);
            for (int index = 0; index < count; index++) {
                steps.append(index + 1).append(". ")
                        .append(route.instructions.get(index)).append('\n');
            }
        }
        routeStepsView.setText(steps.toString());
        navStatusView.setText("Itinéraire calculé • service en ligne best-effort, sans trafic");
    }

    private void recalculateRoute() {
        if (currentDestination == null) {
            toast("Aucune destination à recalculer.");
        } else {
            calculateRoute(currentDestination);
        }
    }

    private void clearRoute() {
        navigationRequestId.incrementAndGet();
        currentRoute = null;
        currentDestination = null;
        if (mapView != null) {
            mapView.clearRoute();
        }
        if (routeSummaryView != null) {
            routeSummaryView.setText("Aucun itinéraire");
        }
        if (routeStepsView != null) {
            routeStepsView.setText("Cherchez une destination pour calculer un itinéraire.");
        }
        if (navStatusView != null) {
            navStatusView.setText("Carte OSM • connexion requise pour les données");
        }
    }

    private void showNavigationError(int requestId, String message, Exception exception) {
        mainHandler.post(() -> {
            if (!destroyed && requestId == navigationRequestId.get()
                    && "NAV".equals(currentPage) && navStatusView != null) {
                String detail = exception.getMessage();
                navStatusView.setText(message + (detail == null ? "" : ": " + detail));
            }
        });
    }

    private void rememberDestination(String destination) {
        Set<String> recent = new TreeSet<>(driveSettingsPreferences().getStringSet(
                "recent_destinations", new TreeSet<>()));
        recent.remove(destination);
        recent.add(destination);
        while (recent.size() > 5) {
            recent.remove(recent.iterator().next());
        }
        driveSettingsPreferences().edit().putStringSet("recent_destinations", recent).apply();
    }

    private void saveFavorite() {
        if (currentDestination == null) {
            toast("Calculez d'abord un itinéraire.");
            return;
        }
        Set<String> favorites = new TreeSet<>(driveSettingsPreferences().getStringSet(
                "favorite_destinations", new TreeSet<>()));
        favorites.add(currentDestination.name);
        driveSettingsPreferences().edit().putStringSet("favorite_destinations", favorites).apply();
        toast("Destination ajoutée aux favoris.");
    }

    private void showRecentDestinations() {
        Set<String> recent = driveSettingsPreferences().getStringSet(
                "recent_destinations", new TreeSet<>());
        showSavedDestinations("Destinations récentes", recent);
    }

    private void showFavorites() {
        Set<String> favorites = driveSettingsPreferences().getStringSet(
                "favorite_destinations", new TreeSet<>());
        showSavedDestinations("Favoris", favorites);
    }

    private void showSavedDestinations(String title, Set<String> saved) {
        if (saved.isEmpty()) {
            toast("Aucune destination enregistrée.");
            return;
        }
        String[] names = saved.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle(title).setItems(names, (dialog, index) -> {
            if (destinationInput != null) {
                destinationInput.setText(names[index]);
                searchDestination();
            }
        }).setNegativeButton("Fermer", null).show();
    }

    private void speakRouteSummary(RoutePlan route) {
        if (!ttsReady || textToSpeech == null || route.instructions.isEmpty()) {
            return;
        }
        String speech = String.format(Locale.FRENCH,
                "Itinéraire calculé. %.0f kilomètres. Environ %d minutes. Première étape : %s.",
                route.distanceMeters / 1000d, Math.round(route.durationSeconds / 60d),
                route.instructions.get(0));
        textToSpeech.speak(speech, TextToSpeech.QUEUE_FLUSH, null, "nexus-route-summary");
    }

    private android.content.SharedPreferences driveSettingsPreferences() {
        return getSharedPreferences("nexus-drive-settings", MODE_PRIVATE);
    }

    private void recenterMap() {
        if (!hasFreshLocation()) {
            toast("Position GPS absente ou périmée.");
            return;
        }
        mapView.showPosition(toGeoPoint(currentLocation));
    }

    private boolean hasFreshLocation() {
        if (currentLocation == null) {
            return false;
        }
        long ageMillis = System.currentTimeMillis() - currentLocation.getTime();
        return ageMillis >= 0 && ageMillis <= 15000L;
    }

    private static GeoPoint toGeoPoint(Location location) {
        return new GeoPoint(location.getLatitude(), location.getLongitude());
    }

    private void ensureGpsForCurrentPage() {
        boolean needed = activityResumed
                && ("HOME".equals(currentPage) || "NAV".equals(currentPage));
        if (!needed) {
            stopGps();
            return;
        }
        if (!gpsMonitor.isPermissionGranted()) {
            if (!locationPrompted) {
                locationPrompted = true;
                requestPermissions(new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                }, REQUEST_LOCATION);
            }
            updateGpsViews();
            return;
        }
        gpsMonitor.start(gpsListener);
    }

    private void requestGpsPermission() {
        if (gpsMonitor.isPermissionGranted()) {
            ensureGpsForCurrentPage();
            return;
        }
        locationPrompted = true;
        requestPermissions(new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
        }, REQUEST_LOCATION);
    }

    private void stopGps() {
        if (gpsMonitor != null) {
            gpsMonitor.stop();
        }
    }

    private void updateGpsViews() {
        if (speedView != null) {
            if (speedPanelView != null) {
                speedPanelView.setVisibility(
                        driveSettings.isSpeedWidgetEnabled() ? View.VISIBLE : View.GONE);
            }
            speedView.setText(hasFreshLocation() && currentLocation.hasSpeed()
                    ? String.valueOf(Math.round(currentLocation.getSpeed() * 3.6f)) : "--");
        }
        if (gpsStatusView != null) {
            if (!gpsMonitor.isPermissionGranted()) {
                gpsStatusView.setText("AUTORISATION GPS NON ACCORDÉE");
            } else if (!hasFreshLocation()) {
                gpsStatusView.setText("GPS EN ATTENTE / SIGNAL PERDU");
            } else {
                gpsStatusView.setText(String.format(Locale.getDefault(),
                        "FIX GPS • ±%.0f m", currentLocation.getAccuracy()));
            }
        }
        if (navSpeedView != null && "NAV".equals(currentPage)) {
            navSpeedView.setText(hasFreshLocation() && currentLocation.hasSpeed()
                    ? Math.round(currentLocation.getSpeed() * 3.6f) + " km/h • GPS"
                    : "-- km/h • GPS");
        }
        if (navStatusView != null && "NAV".equals(currentPage)
                && currentRoute == null && !hasFreshLocation()) {
            navStatusView.setText("Signal GPS indisponible ou périmé");
        }
    }

    private void updateClock() {
        Date now = new Date();
        if (clockView != null) {
            int visibility = driveSettings.isClockEnabled() ? View.VISIBLE : View.GONE;
            clockView.setVisibility(visibility);
            dateView.setVisibility(visibility);
            clockView.setText(DateFormat.getTimeInstance(DateFormat.SHORT).format(now));
        }
        if (dateView != null) {
            dateView.setText(DateFormat.getDateInstance(DateFormat.MEDIUM).format(now));
        }
    }

    private void mediaControl(int control) {
        DeezerBridge.Snapshot snapshot = DeezerBridge.read(this);
        if (!snapshot.accessGranted) {
            toast("Autorisez l'accès aux notifications média dans les réglages.");
            return;
        }
        if (!snapshot.sessionAvailable) {
            toast("Aucune session Deezer active.");
            return;
        }
        switch (control) {
            case 0:
                if (snapshot.canSkipPrevious) {
                    DeezerBridge.skipPrevious(this);
                }
                break;
            case 1:
                if (snapshot.canPlayPause) {
                    DeezerBridge.playPause(this);
                }
                break;
            case 2:
                if (snapshot.canSkipNext) {
                    DeezerBridge.skipNext(this);
                }
                break;
            default:
                return;
        }
        mainHandler.postDelayed(() -> {
            if (!destroyed && "AUDIO".equals(currentPage)) {
                updateDeezerUi();
            }
        }, 500L);
    }

    private View deezerWidget() {
        LinearLayout outer = panel();
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.addView(label("DEEZER", 10, GOLD, true), verticalMargin(0, 5, 0));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        deezerArtworkView = new ImageView(this);
        deezerArtworkView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        deezerArtworkView.setImageResource(android.R.drawable.ic_media_play);
        row.addView(deezerArtworkView, new LinearLayout.LayoutParams(dp(58), dp(58)));
        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(dp(10), 0, dp(8), 0);
        deezerTitleView = label("Aucune musique détectée", 14, WHITE, true);
        deezerArtistView = label("Deezer non détecté", 11, MUTED, false);
        deezerStatusView = label("", 9, GOLD, false);
        deezerTitleView.setSingleLine(true);
        deezerArtistView.setSingleLine(true);
        deezerTitleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        deezerArtistView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        deezerTitleView.setSingleLine(true);
        deezerArtistView.setSingleLine(true);
        details.addView(deezerTitleView, verticalMargin(0, 4, 0));
        details.addView(deezerArtistView, verticalMargin(0, 3, 0));
        details.addView(deezerStatusView);
        row.addView(details, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        deezerPreviousButton = action("‹", () -> mediaControl(0));
        deezerToggleButton = action("▶ / ❚❚", () -> mediaControl(1));
        deezerNextButton = action("›", () -> mediaControl(2));
        row.addView(deezerPreviousButton, new LinearLayout.LayoutParams(dp(54), dp(50)));
        LinearLayout.LayoutParams toggleParams =
                new LinearLayout.LayoutParams(dp(88), dp(50));
        toggleParams.leftMargin = dp(6);
        row.addView(deezerToggleButton, toggleParams);
        LinearLayout.LayoutParams nextParams =
                new LinearLayout.LayoutParams(dp(54), dp(50));
        nextParams.leftMargin = dp(6);
        row.addView(deezerNextButton, nextParams);
        outer.addView(row);
        outer.setOnClickListener(view -> launchDeezer());
        updateDeezerUi();
        return outer;
    }

    private View connectivityWidget() {
        LinearLayout box = panel();
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(label("RÉSEAU", 10, GOLD, true),
                new LinearLayout.LayoutParams(dp(76), ViewGroup.LayoutParams.WRAP_CONTENT));
        networkStatusView = label("Vérification…", 10, WHITE, false);
        box.addView(networkStatusView,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(label("BLUETOOTH", 10, GOLD, true),
                new LinearLayout.LayoutParams(dp(100), ViewGroup.LayoutParams.WRAP_CONTENT));
        bluetoothStatusView = label("Vérification…", 10, WHITE, false);
        box.addView(bluetoothStatusView,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        updateConnectivityUi();
        return box;
    }

    private void updateDeezerUi() {
        if (deezerTitleView == null) {
            return;
        }
        DeezerBridge.Snapshot snapshot = DeezerBridge.read(this);
        deezerTitleView.setText(snapshot.title);
        deezerArtistView.setText(snapshot.artist);
        if (!snapshot.accessGranted) {
            deezerStatusView.setText("Autorisation de notifications requise");
        } else if (!snapshot.sessionAvailable) {
            deezerStatusView.setText("Deezer non détecté • ouvrez l'application");
        } else {
            deezerStatusView.setText(snapshot.playing ? "EN LECTURE" : "EN PAUSE");
        }

        setControlEnabled(deezerPreviousButton,
                snapshot.sessionAvailable && snapshot.canSkipPrevious);
        setControlEnabled(deezerToggleButton,
                snapshot.sessionAvailable && snapshot.canPlayPause);
        setControlEnabled(deezerNextButton,
                snapshot.sessionAvailable && snapshot.canSkipNext);

        String trackKey = snapshot.sessionAvailable
                ? snapshot.title + '\n' + snapshot.artist : null;
        if (deezerArtworkView != null && !java.util.Objects.equals(
                trackKey, displayedArtworkTrack)) {
            deezerArtworkView.setImageDrawable(null);
            displayedArtwork = null;
            displayedArtworkTrack = trackKey;
            if (snapshot.artwork != null) {
                int maxDimension = dp(128);
                int sourceWidth = snapshot.artwork.getWidth();
                int sourceHeight = snapshot.artwork.getHeight();
                if (sourceWidth > maxDimension || sourceHeight > maxDimension) {
                    float scale = Math.min(maxDimension / (float) sourceWidth,
                            maxDimension / (float) sourceHeight);
                    displayedArtwork = Bitmap.createScaledBitmap(snapshot.artwork,
                            Math.max(1, Math.round(sourceWidth * scale)),
                            Math.max(1, Math.round(sourceHeight * scale)), true);
                } else {
                    displayedArtwork = snapshot.artwork;
                }
                deezerArtworkView.setImageBitmap(displayedArtwork);
            } else {
                deezerArtworkView.setImageResource(android.R.drawable.ic_media_play);
            }
        }
    }

    private void setControlEnabled(TextView control, boolean enabled) {
        if (control != null) {
            control.setEnabled(enabled);
            control.setAlpha(enabled ? 1f : 0.42f);
        }
    }

    private void updateConnectivityUi() {
        if (networkStatusView == null && bluetoothStatusView == null) {
            return;
        }
        ConnectivityStatus status = ConnectivityStatus.read(this);
        if (networkStatusView != null) {
            String internet = status.internetValidated
                    ? " • Internet vérifié" : status.networkConnected
                    ? " • Internet non confirmé" : "";
            networkStatusView.setText(status.network + internet);
        }
        if (bluetoothStatusView != null) {
            bluetoothStatusView.setText(status.bluetooth);
        }
    }

    private void refreshLiveStatus() {
        if ("HOME".equals(currentPage) || "AUDIO".equals(currentPage)) {
            updateDeezerUi();
        }
        if ("HOME".equals(currentPage) || "SYSTEM".equals(currentPage)
                || "SETTINGS".equals(currentPage)) {
            updateConnectivityUi();
        }
    }

    private void launchDeezer() {
        Intent intent = getPackageManager().getLaunchIntentForPackage("deezer.android.app");
        if (intent != null) {
            startActivity(intent);
        } else {
            launchByAnyName("deezer");
        }
    }

    private void showVehicleCandidates() {
        content.addView(label("Recherche des paquets candidats…", 12, MUTED, false));
        worker.execute(() -> {
            List<String> candidates = vehicleBridge.discoverCandidates();
            mainHandler.post(() -> {
                if (destroyed || !"VEHICLE".equals(currentPage)) {
                    return;
                }
                String report = candidates.isEmpty()
                        ? "Aucun paquet candidat détecté. Le service peut être intégré au firmware."
                        : android.text.TextUtils.join("\n", candidates);
                new AlertDialog.Builder(this)
                        .setTitle("Paquets candidats uniquement")
                        .setMessage(report)
                        .setPositiveButton("OK", null)
                        .show();
            });
        });
    }

    private void exportDiagnostic() {
        content.addView(label("Diagnostic en cours…", 12, MUTED, false));
        worker.execute(() -> {
            try {
                String report = DiagnosticReport.collect(this);
                DeviceSnapshot snapshot = DeviceSnapshot.capture(this);
                String fullReport = report + "\n" + snapshot.summary();
                mainHandler.post(() -> {
                    if (destroyed) {
                        return;
                    }
                    Intent share = new Intent(Intent.ACTION_SEND);
                    share.setType("text/plain");
                    share.putExtra(Intent.EXTRA_SUBJECT, "NEXUS DRIVE — diagnostic");
                    share.putExtra(Intent.EXTRA_TEXT, fullReport);
                    startActivity(Intent.createChooser(share, "Partager le rapport"));
                });
            } catch (RuntimeException exception) {
                mainHandler.post(() -> {
                    if (!destroyed) {
                        toast("Diagnostic impossible : " + exception.getMessage());
                    }
                });
            }
        });
    }

    private List<ApplicationInfo> launchableApps() {
        List<ApplicationInfo> apps = new ArrayList<>();
        PackageManager manager = getPackageManager();
        for (ApplicationInfo app : manager.getInstalledApplications(0)) {
            if (!getPackageName().equals(app.packageName)
                    && manager.getLaunchIntentForPackage(app.packageName) != null) {
                apps.add(app);
            }
        }
        apps.sort((left, right) -> String.valueOf(manager.getApplicationLabel(left))
                .compareToIgnoreCase(String.valueOf(manager.getApplicationLabel(right))));
        return apps;
    }

    private void launchPackage(String packageName) {
        Intent launch = getPackageManager().getLaunchIntentForPackage(packageName);
        if (launch == null) {
            toast("Application non installée ou sans écran de lancement.");
            return;
        }
        try {
            startActivity(launch);
        } catch (ActivityNotFoundException exception) {
            toast("Impossible d'ouvrir cette application.");
        }
    }

    private void launchByName(String keyword) {
        launchByAnyName(keyword);
    }

    private void launchByAnyName(String... keywords) {
        for (ApplicationInfo app : getPackageManager().getInstalledApplications(0)) {
            String label = String.valueOf(getPackageManager().getApplicationLabel(app))
                    .toLowerCase(Locale.ROOT);
            String packageName = app.packageName.toLowerCase(Locale.ROOT);
            for (String keyword : keywords) {
                String query = keyword.toLowerCase(Locale.ROOT);
                if (label.contains(query) || packageName.contains(query)) {
                    if (getPackageManager().getLaunchIntentForPackage(app.packageName) != null) {
                        launchPackage(app.packageName);
                        return;
                    }
                }
            }
        }
        toast("Application compatible introuvable.");
    }

    private void openSettings(String action) {
        try {
            startActivity(new Intent(action));
        } catch (ActivityNotFoundException exception) {
            toast("Réglage Android indisponible sur cet appareil.");
        }
    }

    private void openHomeSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (ActivityNotFoundException exception) {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
        }
    }

    private String gpsDescription() {
        if (!hasFreshLocation()) {
            return "Vitesse GPS indisponible (pas de fix récent).";
        }
        return currentLocation.hasSpeed()
                ? Math.round(currentLocation.getSpeed() * 3.6f) + " km/h • GPS"
                : "Fix GPS reçu; vitesse fournie par le capteur indisponible.";
    }

    private String positionDescription() {
        if (!hasFreshLocation()) {
            return "Coordonnées et précision indisponibles.";
        }
        return String.format(Locale.getDefault(), "%.5f, %.5f • précision ±%.0f m",
                currentLocation.getLatitude(), currentLocation.getLongitude(),
                currentLocation.getAccuracy());
    }

    private void deactivateMap() {
        if (mapResumed) {
            mapView.onPause();
            mapResumed = false;
        }
        if (mapStarted) {
            mapView.onStop();
            mapStarted = false;
        }
    }

    private void syncMapLifecycle() {
        boolean shouldRun = "NAV".equals(currentPage) && mapView != null && activityStarted;
        if (!shouldRun) {
            deactivateMap();
            return;
        }
        if (!mapStarted) {
            mapView.onStart();
            mapStarted = true;
        }
        if (activityResumed && !mapResumed) {
            mapView.onResume();
            mapResumed = true;
        } else if (!activityResumed && mapResumed) {
            mapView.onPause();
            mapResumed = false;
        }
    }

    private LinearLayout panel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(10), dp(12), dp(10));
        panel.setBackgroundColor(PANEL);
        return panel;
    }

    private View infoCard(String title, String value) {
        LinearLayout card = panel();
        card.addView(label(title, 10, GOLD, true), verticalMargin(0, 0, 5));
        TextView details = label(value, 12, WHITE, false);
        details.setMaxLines(3);
        card.addView(details);
        card.setLayoutParams(verticalMargin(0, 0, 7));
        return card;
    }

    private View shortcut(String title, String subtitle, Runnable action) {
        LinearLayout tile = panel();
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.addView(label(title, 12, GOLD, true), verticalMargin(0, 0, 5));
        tile.addView(label(subtitle, 10, WHITE, false));
        tile.setOnClickListener(view -> action.run());
        return tile;
    }

    private TextView action(String text, Runnable callback) {
        TextView button = label(text, 11, WHITE, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(10), dp(8), dp(10), dp(8));
        button.setBackgroundColor(Color.rgb(51, 47, 37));
        button.setOnClickListener(view -> callback.run());
        return button;
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        if (bold) {
            view.setTypeface(null, android.graphics.Typeface.BOLD);
        }
        return view;
    }

    private LinearLayout.LayoutParams verticalMargin(int width, int bottom, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                width == 0 ? ViewGroup.LayoutParams.MATCH_PARENT : width,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(top);
        params.bottomMargin = dp(bottom);
        return params;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, dp(76), 1f);
    }

    private LinearLayout.LayoutParams weightedMargin() {
        LinearLayout.LayoutParams params = weight();
        params.leftMargin = dp(7);
        return params;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
