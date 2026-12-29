# Build and signing

## Requirements

- JDK 17
- Android SDK Platform 35 and Build Tools installed through Android Studio or
  `sdkmanager`
- Gradle Wrapper (the checked-in wrapper pins Gradle 8.7)
- Android Gradle Plugin 8.6.1 (resolved by Gradle)

The app has `minSdk 26`, compiles against API 35, and targets API 27 for the
Android 8.1 head-unit environment. It contains no ABI-specific native code.

## Build locally

```sh
./gradlew testDebugUnitTest assembleDebug
```

For a locally installable signed release, configure a private keystore outside
the repository and pass its path and credentials as Gradle properties:

```sh
./gradlew assembleRelease \
  -PnexusStoreFile=/absolute/path/to/release.jks \
  -PnexusStorePassword="$NEXUS_STORE_PASSWORD" \
  -PnexusKeyAlias="$NEXUS_KEY_ALIAS" \
  -PnexusKeyPassword="$NEXUS_KEY_PASSWORD"
```

The release task deliberately fails if signing properties are absent. Never
commit a keystore, passwords, or provider credentials.

## GitHub Actions release artifact

The `Android APK` workflow builds, tests, verifies the APK's package metadata,
signs it, and uploads the release APK. Configure repository secrets
`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and
`ANDROID_KEY_PASSWORD` before running the workflow. The keystore secret is the
base64 encoding of the private release keystore. Without these secrets, the
workflow fails at signing rather than publishing an unsigned APK as a release.

The resulting APK is an arm32-compatible Java application (no `lib/*.so`).
Actual installation and operation on the named head unit still require a
hardware test.
