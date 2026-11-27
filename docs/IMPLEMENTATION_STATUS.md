# AURA implementation status

## Delivered foundation

- Kotlin + Jetpack Compose Android application shell.
- Premium dark AURA theme and four primary navigation surfaces.
- Privacy-respecting local-library scan through Android MediaStore.
- Android 8 through Android 15 audio-library permission handling.
- Local title, artist, album, duration and content URI discovery.
- Search across title, artist and album.
- Media3 ExoPlayer owned by a `MediaSessionService` for background-capable playback and system media-control integration.

## Delivered in 0.2.0

- Home is the all-songs library, with persistent sort modes and list/grid view selection.
- Compact now-playing bar opens a full control center; Android Back collapses it to the compact bar.
- Playback transport, shuffle and repeat controls are connected to the Media3 queue.
- Persistent local favourites and named playlists, including player-level "Add to playlist".
- Settings routes to real Audio Effects, Equalizer, Themes and Lyrics preference screens.
- Username and avatar selection persist locally; the avatar uses the initial `R` until an image is selected.
- Standard Android Equalizer, BassBoost and LoudnessEnhancer settings persist and are applied by the playback service to AURA's own ExoPlayer audio session when supported by the device.
- Dolby and other OEM audio processors remain system-owned and are not disabled or replaced by AURA.

## Planned modules

- Persistent playlists, queue, favourites, recent plays and playback history.
- Full player with transport controls, notification artwork and Android widgets.
- LRC parsing, lyrics display and synchronized highlighting.
- Equalizer and optional Android audio effects. Effects will never claim to replace Dolby Atmos; AURA will preserve compatible system effects on Motorola devices and headphones.
- Device profiles for wired and Bluetooth audio routes.
- Network sources: direct streams, SMB and DLNA discovery/playback.
- Official music-service adapters where providers expose supported APIs and user authorization.
- An opt-in RIYA bridge with explicit local authorization and no plaintext credentials.
- Light, gradient and seasonal themes plus a customizable home layout.

## Format support

Media3 uses Android platform decoders and supports the formats available on the device. The planned decoder strategy adds optional extension modules only where their licensing, maintenance and APK-size trade-offs are acceptable. AURA will report unsupported files clearly rather than misrepresent compatibility.

## Build requirements

- Android Studio Ladybug or newer, with JDK 17 and Android SDK Platform 35.
- Internet access for the first Gradle dependency sync.
- An Android 8.0+ device or emulator; a physical device is recommended to validate audio routing and system Dolby Atmos behaviour.
