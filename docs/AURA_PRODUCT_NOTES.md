# AURA product notes

This is the short, human-readable description of the application. It lives beside
the source so future changes can be checked against the product rather than only the
current screen layout.

## The listening flow

1. AURA opens on Home and shows the local collection immediately.
2. Tapping a song sends the queue to the background playback service.
3. The mini-player stays available on Home, Search, and Library.
4. Tapping the mini-player opens Player, where artwork, transport controls, effects,
   playlists, and Sleep mode live together.
5. Android’s notification and lock screen use the same MediaSession state as the app.

## Time-aware behavior

The greeting is calculated from the device’s local hour and refreshed while the app is
open: morning is 05:00–11:59, afternoon is 12:00–16:59, evening is 17:00–20:59,
and night covers the remaining hours.

Sleep mode stores an absolute end timestamp, not a number of UI ticks. The view model
and playback service compare that timestamp with `System.currentTimeMillis()`. The
service performs the final pause, so the timer can still work when the activity is
backgrounded.

## Audio behavior

AURA uses Media3/ExoPlayer for playback and Android’s standard `Equalizer`,
`BassBoost`, and `LoudnessEnhancer` effects when the device supports them. Unsupported
effects fail quietly and leave playback available. The app deliberately preserves
system audio processing such as Dolby Atmos instead of trying to control it through an
unofficial API.

## Visual language

The UI is recognisably AURA: dark near-black surfaces, violet and pink accents,
generous artwork, rounded cards, and restrained typography. The Riya avatar is treated
as a user/profile image; the app still has a safe AURA/R fallback when no image exists.

## What should remain true

- Local playback must not depend on a network connection.
- Every visible setting must have a state and persistence path.
- Optional sources must degrade without breaking local playback.
- User media permissions and selected artwork must use Android APIs.
- The service, not a composable, owns playback and timer enforcement.
