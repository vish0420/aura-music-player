# AURA Music Player

AURA is a native Android music player built around a simple idea: local music should
feel personal, dependable, and polished without requiring an account or an internet
connection. The app is offline-first, while its architecture leaves room for streams,
network libraries, and officially supported online-service adapters later.

The name AURA reflects the product direction: a calm visual listening space rather
than a collection of technical controls. The interface uses a dark violet palette,
large artwork, compact navigation, and a dedicated Player page. The supplied AURA/Riya
image can be used as the launcher artwork and as the in-app profile image.

## What is in the app today

- Local songs discovered through Android MediaStore.
- Search by title, artist, and album.
- List and grid library layouts with persistent sorting.
- Favourites and named playlists.
- Media3 playback with a background `MediaSessionService`.
- Compact mini-player plus a full Player page.
- Notification, lock-screen, headset, and Bluetooth transport through Media3.
- Sleep mode with preset durations, custom minutes, and a system-clock deadline.
- AURA equalizer presets, bass boost, and loudness controls where Android exposes them.
- Lyrics preferences, themes, username, and avatar settings.

## Product boundaries

AURA does not replace the phone manufacturer’s audio processing. On devices such as
Motorola phones, Dolby Atmos or another OEM audio layer remains system-owned. AURA
applies its own standard Android effects only to its player session and avoids claiming
to reproduce proprietary Dolby processing.

Network playback, SMB/DLNA, lyrics parsing, widgets, and optional RIYA integration
are planned extension points. They should be added behind small interfaces so the
offline player remains useful when those services are unavailable.

## Open and run

Open this folder in Android Studio, allow Gradle to sync, and run the `app`
configuration on an Android 8.0+ device or emulator. A physical phone is best for
checking artwork extraction, wired/Bluetooth routing, notification controls, and OEM
audio behavior.

## Project shape

`MainActivity.kt` owns the Compose navigation shell and the AURA screens. Library code
reads MediaStore and turns rows into `Track` values. `PlaybackViewModel` exposes a
small UI state and sends commands to `AuraPlaybackService`; the service owns ExoPlayer
and the MediaSession so playback can continue when the activity is not visible.

Settings are kept in one repository and exposed as a state flow. This is intentional:
every visible toggle has a real persistence path, and the playback service observes
the same settings when it applies audio effects.

## Roadmap

The next implementation slices are local MediaStore scanning and metadata, a persistent queue/library, playback controls and notification integration, then audio effects, lyrics, streams, SMB/DLNA, widgets, and optional RIYA integration. Dolby Atmos remains system-owned: AURA will avoid disabling or replacing compatible device processing.

## Design principles

Offline-first and privacy-respecting, with graceful degradation when optional services
are unavailable. Online integrations use official APIs only. A setting should not
appear in the UI until its behavior is connected end to end.
