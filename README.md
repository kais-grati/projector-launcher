# Projector Home

A custom home launcher for the TCL ProjectorC1 (Android TV, 1920x1080), built directly
against the Android SDK without Gradle.

## Demo

[![Projector Home tour](design/launcher-tour.gif)](design/launcher-tour.mp4)

An 18-second tour of the app deck, Jellyfin movie shelf, and sports board. Click the
preview to open the full MP4.

## Why

Stock TV launchers are built to surface ads, sponsored rows, and content you do not
own. This one is built around the things that actually get used: installed apps, a
Jellyfin library, and the sports you follow. It stays on native Android views, keeps
network work off the main thread, and is designed for the constrained hardware found in
many TVs and projectors.

## Features

- App wall: Wholphin, YouTube, Spotify, Twitch, Prime Video.
- Jellyfin movie section: featured film, continue watching, recently added.
- Sports board: featured result, latest-results rail, All / Football / Basketball /
  Motorsport filters, and upcoming fixtures. Data comes from TheSportsDB and is cached
  between launches.
- Inline all-apps panel that pulls installed apps onto the home screen.
- Live system performance widget (CPU clock, memory, swap).
- Right-edge Apps / Movies / Sports section rail.
- Remote Settings button support via an accessibility key-event filter.

## Build

Requirements:

- JDK 17
- Android SDK build-tools 35.0.0 and platform android-35
- `adb` for install

`build.sh` looks for `ANDROID_HOME` (or `$HOME/tools/android-sdk`) and `JAVA_HOME`
(or `$HOME/tools/jdk-17*`). `setup-toolchain.sh` can download a local JDK and SDK if
needed.

Create an untracked `secrets.properties` in the project root:

```
jellyfin.token=<Jellyfin API key>
jellyfin.url=http://192.168.1.10:8096
jellyfin.user=<Jellyfin user id>
jellyfin.library=<Jellyfin movie library id>
```

`build.sh` generates `Secrets.java` from these values into the ignored `build/`
directory, so credentials are never committed. The app still builds and shows the
bundled placeholder feed when these values are empty.

Then:

```bash
./build.sh
adb install -r build/app.apk
```

The sports feed uses TheSportsDB's public test key.

## Home role and remote key

The launcher runs as HOME. If the accessibility service is used for the remote's
Settings button, enable it after installing or updating the APK (Android disables
accessibility services on package updates):

```bash
adb shell settings put secure enabled_accessibility_services com.projectorhome/com.projectorhome.KeyFilterService
adb shell settings put secure accessibility_enabled 1
```

Do not force-stop the launcher package afterwards; that clears the accessibility
binding.

## Design

`design/projector-home-scroll.html` is the overall visual reference.
`design/movies-studies.html` compares three Movies-section directions; the Marquee
layout (feature plus a live Up next column) is the one implemented.
`design/sports-apple-concepts.html` contains the sports directions, and the implemented
Live Board is shown in `design/sports-concept-live-board.png`.
