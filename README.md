# Projector Home

A custom home launcher for the TCL ProjectorC1 (Android TV, 1920x1080), built directly
against the Android SDK without Gradle.

## Features

- App wall: Wholphin, YouTube, Spotify, Twitch, Prime Video.
- Live movie section from Jellyfin: hero, continue watching, recently added.
- Sports highlights feed: latest result per league pulled from TheSportsDB at startup,
  cached between launches, with YouTube highlight links.
- Inline all-apps panel that pulls the installed apps onto the home screen.
- Live system performance widget (CPU clock, memory, swap).
- Right-edge Apps / Movies / Sports section rail.
- Remote Settings button support via an accessibility key-event filter.

## Build

Requirements:

- JDK 17
- Android SDK build-tools 35.0.0 and platform android-35
- `adb` for install

`build.sh` expects the SDK at `/home/kais/tools/android-sdk` and the JDK under
`/home/kais/tools/jdk-17*`. Adjust the paths at the top if yours differ.

Create a local, untracked `secrets.properties` in the project root:

```
jellyfin.token=<Jellyfin API key>
```

`build.sh` generates the token into the APK at build time; it is not stored in the
repository.

Then:

```bash
./build.sh
adb install -r build/app.apk
```

The Jellyfin server URL and user id are configured in
`src/com/projectorhome/Jellyfin.java`. The sports feed uses TheSportsDB's public test
key.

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

`design/projector-home-scroll.html` is the visual reference, with layout previews and
device screenshots alongside it. `design/movies-studies.html` compares three
Movies-section directions; the Marquee layout (feature plus a live Up next column) is
the one implemented.
