# Architecture

The application retains application ID `com.nexusdrive.vehicle` and version
code 10 from the supplied source export. It is a Java 8 source-level Android
app with `minSdk 26`. MapLibre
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

Audio controls attach to Android media sessions exposed through the platform's
notification-listener access. No receiver protocol is decoded or modified.
Installed music apps remain independent, preserving R-Link/CarPlay coexistence.

The app does not claim offline routing, downloadable offline map regions, live
traffic, proprietary CAN data, or CarPlay decoding. Those require a validated
offline data/licensing plan or hardware/provider documentation. A network map
may show cached tiles if the map SDK/provider has them, but that is not treated
as a downloaded offline region. OpenFreeMap service availability and terms must
be reviewed before production deployment; OSM attribution remains required.
