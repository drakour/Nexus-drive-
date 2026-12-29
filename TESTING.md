# Testing and verification

## Automated checks

GitHub Actions runs unit tests and assembles a debug APK (signed by the Android
debug key). It verifies the APK package metadata and ARMv7 native library
contents before publishing the artifact. A signed release APK is built only
when the release signing secrets are configured. `core` includes tests for
coordinate bounds, route geometry validation, and immutable route data.

## Hardware acceptance checklist

No compatible Android 8.1 head unit or original NEXUS DRIVE sources were
available during implementation. These checks therefore remain unverified:

- install/launch/restart on the MT6580 unit, landscape rendering at 1280x720,
  startup time, memory pressure, and thermal/performance behavior;
- granting/denying GPS permission, GPS speed/accuracy, background lifecycle,
  and navigation behavior without network;
- map style loading and route/geocoding provider availability in the car's
  network environment;
- notification-listener authorization and control of the unit's music player;
- installed-app launchability and R-Link/CarPlay coexistence;
- OEM CAN service integration and vehicle data (no interface documentation
  or service APK was supplied).

The app exposes no simulated CAN values. Traffic and downloaded offline regions
are not implemented/configured and must not be considered tested or supported.
