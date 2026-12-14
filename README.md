# RideTrack

A free Android app for motorcyclists: live map, ride recording with telemetry (speed, lean angle, G-force, altitude), ride history with charts, GPX export, bike profiles and a compact music controller for whatever app is playing. No ads, no accounts, no paid services — ride data stays on the device unless you export it.

## Features

- **Live map** — MapLibre Native with OpenFreeMap vector tiles (no API key). Bright style for planning; switches to a high-contrast dark style while recording.
- **Ride cockpit** — while recording the map turns into a heading-up "road ahead" view (zoomed in, aimed ahead of the rider, no turn instructions) with a HUD showing speed, time, distance, average/max speed, live lean angle and G-force, plus the recorded trail drawn behind you.
- **Ride recording** — a location-typed foreground service with a persistent notification (Stop action). Before starting you pick **Road / Track** mode and (optionally) a **bike profile**, followed by a 5-second countdown. Recording keeps running with the screen off.
- **Ride history** — every ride with duration and distance; the detail screen shows the route, per-ride stats, charts across the whole ride (speed, lean angle, G-force, altitude), **GPX 1.1 export** via the system document picker, and **Delete ride**.
- **Lean angle** — accelerometer-based (portrait, upright, screen facing the rider), with a calibration screen in Settings. Right lean is drawn upward in amber from the 0° centre line, left lean downward in blue to 90° L. Older rides without attitude data show a note instead.
- **Bike profiles** — add bikes in Settings (model, tyres, engine capacity); pick one when you start recording. Deleting a bike keeps its rides.
- **Music mini-player** — docked above the tab bar, never over the map HUD: album art, title/artist, previous / play-pause / next for the active media session. Enabled through Android's *Notification access* (media sessions only — notification content is never read).

## Tech stack

- Kotlin, Jetpack Compose + Material 3, MVVM + Repository, unidirectional data flow
- Hilt (KSP), Coroutines + Flow, Room (v4, with migrations and exported schemas)
- FusedLocationProviderClient (Google Play Services)
- MapLibre Native Android SDK with OpenFreeMap styles and tiles
- MediaSessionManager / MediaController for the music controls
- minSdk 24, targetSdk 37; Gradle Kotlin DSL + version catalog

## Project layout

```
app/src/main/java/com/example/ridetrack/
  data/       Room entities, DAOs, repositories (rides, bikes, location, export, media)
  domain/     models, ride stats, GPX formatter, geo maths
  service/    TrackingService foreground service + state/controller
  sensors/    accelerometer, attitude calculator, calibration store
  media/      notification listener + MediaSession repository
  ui/         Compose screens (map, history, settings, permissions, music)
  di/         Hilt modules
```

## Building

```bash
./gradlew assembleDebug     # debug APK
./gradlew assembleRelease   # minified release APK
./gradlew testDebugUnitTest # JVM unit tests
./gradlew lint
```

Open the folder in Android Studio (a recent version with AGP 9 support) or use the Gradle wrapper from a terminal.

**Release signing:** `release` currently signs with the debug key so a minified build can be installed for testing. Replace `signingConfig = signingConfigs.getByName("debug")` in `app/build.gradle.kts` with a real release keystore before publishing anywhere.

**Package name:** the app id is `com.example.ridetrack` — rename it to your own domain before shipping on Google Play.

## Permissions

- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` — live map and ride recording
- `ACCESS_BACKGROUND_LOCATION` — keeps recording with the screen off (requested last, from its own explanation step)
- `POST_NOTIFICATIONS` + `FOREGROUND_SERVICE_LOCATION` — the persistent recording notification
- `INTERNET` — map style and tiles from OpenFreeMap
- *Notification access* (special access, off by default) — only for the music mini-player's media sessions

## Privacy

All ride data is stored locally in a Room database. Nothing leaves the device unless you explicitly export a GPX file. Coordinates are never logged.

## Known limitations

- Lean angle assumes the phone is mounted upright in portrait, screen facing the rider; calibrate in Settings before trusting it.
- Location fixes are throttled by Android's stationary detection (~7 s cadence while stopped).
- The music mini-player controls whatever media session is active; apps that restrict background playback (e.g. free-tier streaming services) may refuse the commands.
- Map tiles/styles require a network connection (OpenFreeMap; attribution is shown on the map and in history previews).

## License

MIT — see [LICENSE](LICENSE).
