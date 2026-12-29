# Build and signing

## Requirements

- JDK 17
- Android SDK Platform 35 and Build Tools installed through Android Studio or
  `sdkmanager`
- Gradle Wrapper (the checked-in wrapper pins Gradle 8.7)
- Android Gradle Plugin 8.6.1 (resolved by Gradle)

The app has `minSdk 26`, compiles against API 35, targets API 27 for Android
8.1, and packages only MapLibre's `armeabi-v7a` native library.

## Build locally

```sh
./gradlew testDebugUnitTest assembleDebug
```

Install the debug APK over ADB with:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`-r` works only when the installed app has the same signing certificate. Select
NEXUS DRIVE in Android's Home/launcher settings to use it as the default; the
app does not force that choice. For a file-manager install, copy the APK to the
head unit and approve the Android package-installer prompt.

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

The `Android APK` workflow builds, tests, verifies APK metadata, and uploads
the debug APK signed by Android's standard debug signing configuration. A signed release artifact
is also built only if repository secrets are configured:
`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and
`ANDROID_KEY_PASSWORD`. The keystore secret is the base64 encoding of the
private release keystore. Without these secrets, the debug artifact remains
available and no unsigned release artifact is published.

The application ID remains `com.nexusdrive.vehicle`. Package ABI filters
exclude non-ARMv7 native code.
Actual installation and operation on the named head unit still require a
hardware test.
