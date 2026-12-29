# NEXUS DRIVE 1.2.0 ULTIMATE

An Android automotive infotainment app targeting Android 8.0+ (API 26), designed
for landscape head units such as the Peugeot 308 T7 display. The project uses
Java and separates navigation, maps, routing, audio, vehicle, CAN, diagnostics,
system, settings, and UI into Gradle modules.

## Current implementation status

This repository was initially a placeholder containing no application sources.
The app retains the `com.nexusdrive.vehicle` package identity and increments
version code to 12, and provides one HOME/LAUNCHER activity, a premium dark dashboard,
embedded native map/routing screen, GPS monitoring, Android media-session
controls, an album-art Deezer cockpit widget and media page, installed-app
discovery, live network/Bluetooth state, configurable geocoding/routing
endpoints, and exportable diagnostics. Select NEXUS DRIVE as the Android Home
app through Settings; the app never changes the default without the user's choice.

MapLibre 11.11.0 supports API 21+ and supplies ARMv7 native code; the APK is
filtered to `armeabi-v7a`. This does not verify the specific Mali-400 driver or
hardware performance. Public map/geocoding/routing endpoints are not production
services. Continuous voice guidance, auto-reroute, live traffic, downloadable
offline regions/routing, and vehicle CAN data are not implemented. See
[ARCHITECTURE.md](ARCHITECTURE.md) and [TESTING.md](TESTING.md) for limitations.
Deezer details require explicit notification-listener authorization and an
active Deezer MediaSession. Bluetooth shows an A2DP/Headset connection only;
it does not identify the connected phone.
The repository does not include a proprietary R-Link/AirLink/CarPlay receiver
service or decoding API; installed receiver apps remain external applications.

## Build

See [BUILD.md](BUILD.md) for local builds, release signing, and GitHub Actions.