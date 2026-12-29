# NEXUS DRIVE ULTIMATE

An Android automotive infotainment app targeting Android 8.0+ (API 26), designed
for landscape head units such as the Peugeot 308 T7 display. The project uses
Java and separates navigation, maps, routing, audio, vehicle, CAN, diagnostics,
system, settings, and UI into Gradle modules.

## Current implementation status

This repository was initially a placeholder containing no application sources.
The app uses the exported `com.nexusdrive.vehicle` package identity and version
code 10, and provides one HOME/LAUNCHER activity, a premium dark dashboard,
embedded native map/routing screen, GPS monitoring, Android media-session
controls, installed-app discovery, configurable geocoding/routing endpoints,
and exportable diagnostics. Select NEXUS DRIVE as the Android Home app through
Settings; the app never changes the default without the user's choice.

MapLibre 11.11.0 supports API 21+ and supplies ARMv7 native code; the APK is
filtered to `armeabi-v7a`. This does not verify the specific Mali-400 driver or
hardware performance. Public map/geocoding/routing endpoints are not production
services. Continuous voice guidance, auto-reroute, live traffic, downloadable
offline regions/routing, and vehicle CAN data are not implemented. See
[ARCHITECTURE.md](ARCHITECTURE.md) and [TESTING.md](TESTING.md) for limitations.

## Build

See [BUILD.md](BUILD.md) for local builds, release signing, and GitHub Actions.