# Architecture

The application retains application ID `com.nexusdrive.vehicle`; version 1.2.0
uses version code 12. It is a Java 8 source-level Android app with `minSdk 26`. MapLibre
Native 11.11.0 declares `minSdk 21`; its Maven AAR includes `armeabi-v7a`
(`libmaplibre.so`, about 8.4 MB) as well as other ABIs. The app filters packaging
to `armeabi-v7a`, so the selected build targets 32-bit ARM. This verifies the
library package has an ARMv7 binary, not that the specific head unit's GPU
driver works. Gradle modules isolate the app shell, UI, shared models,
navigation orchestration, MapLibre map rendering, geocoding/routing providers,
audio session integration, GPS/vehicle abstractions, CAN adapter boundary,
diagnostics, system information, and settings.

Navigation uses a native MapLibre view with OpenFreeMap's OSM-compatible style.
Geocoding and routing are separate replaceable interfaces and their HTTPS
endpoints can be configured in Settings. Defaults are the public Nominatim
geocoder and OSRM demo router: Nominatim requires attribution and is rate
limited to one request per second; the public OSRM service has no production
SLA, key, or guaranteed capacity. They are best-effort only. For daily use,
operate compatible services or use a provider with a documented service
agreement, limits, fees, and data-retention terms. Search terms and coordinates
are sent to the configured provider. No traffic provider is configured.
Maneuver names, remaining distance, ETA, and a one-time Android TTS summary are
shown/read from route data; continuous progress-aware voice guidance and
automatic off-route recalculation are not implemented.

GPS is requested only while the vehicle or navigation view is active. The
system LocationManager provides location; speed is reported only when a valid
GPS fix includes speed. The CAN adapter remains unavailable until a documented,
device-authorized OEM interface is supplied. The app does not probe serial
ports or invent vehicle values.

Audio controls attach to Deezer's Android media session through the existing
notification-listener access component. The user must explicitly grant access
in Android Settings. Track, artist, album art, play state, and available
transport actions come from Deezer's published `MediaSession`; unsupported
metadata/actions are shown as unavailable and controls are disabled. Album art
is scaled for the cockpit widget. There is no Deezer SDK/API integration, and
behavior depends on the installed Deezer version publishing a session.
Connectivity reads Android's active network and API 23 validated-network
capability. Bluetooth distinguishes adapter enabled from an A2DP/Headset
profile connection; a profile connection does not prove a specific phone is
connected. No setting is toggled automatically. No receiver protocol is
decoded or modified. The checked-in project contains no proprietary R-Link,
AirLink, or CarPlay receiver service, decoder, or SDK; installed receiver apps
are only discoverable/launchable through app discovery. This change does not
replace or claim native CarPlay support.

The app does not claim offline routing, downloadable offline map regions, live
traffic, proprietary CAN data, or CarPlay decoding. Those require a validated
offline data/licensing plan or hardware/provider documentation. A network map
may show cached tiles if the map SDK/provider has them, but that is not treated
as a downloaded offline region. OpenFreeMap service availability and terms must
be reviewed before production deployment; OSM attribution remains required.
