# Changelog

## 1.2.0

- Preserved the application ID and launcher; incremented version code to 12.
- Added a Deezer-only MediaSession bridge with session-aware controls, album
  artwork, metadata, and an explicit notification-listener settings path.
- Added cockpit media widget and audio page; unsupported Deezer session actions
  remain disabled instead of being simulated.
- Added real network transport and validated-Internet status plus Bluetooth
  adapter and A2DP/Headset profile status.
- Added Wi-Fi and Bluetooth settings shortcuts; no connectivity setting is
  changed automatically.
- Kept the existing map, GPS, app discovery, vehicle/CAN unavailable state,
  launcher categories, and external receiver app coexistence.
- Did not add or claim a native R-Link/CarPlay decoder; no proprietary receiver
  service or API is present in the source repository.

## 1.0.0 - Initial application project

- Replaced the repository placeholder with a modular Java Android application.
- Added a dark graphite/champagne automotive dashboard and native sections.
- Added provider-based online geocoding/routing, MapLibre rendering, GPS,
  Android media-session controls, app discovery, and diagnostic report export.
- Added CI release build workflow and build, architecture, and test documents.
- Device-specific CAN, offline map downloads/routing, traffic, and head-unit
  integration remain unverified and explicitly unavailable without providers.
