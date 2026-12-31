# ROCK 1.4 test build

## Home and Hostel

Android does not offer a public API for reading Samsung Modes and Routines, Extend Unlock trusted places or saved Google Maps addresses. Version 1.3 had no ROCK location records. ROCK cannot silently grant itself location access.

1. In Android Settings → Apps → rock → Permissions → Location, enable precise location and allow access all the time. On some Android versions grant foreground access first and then revisit the permission.
2. At Home, open rock → Security → Authentication and tap **Home**. Verify with Android and wait up to 15 seconds for a precise GPS or network fix. Repeat at **Hostel** there. The same row removes the saved point after verification. No other screen is required.
3. Keep the accessibility monitor enabled. Without verified location, all protected apps relock on departure regardless of the selected timer. ROCK management always requires verification after a full departure.

The two centers are device-wide across profiles. Each has a 150 m radius. On supported devices Android proximity alerts monitor the boundaries. ROCK listens passively for fixes and can request one network fix on registration or entry. When evidence has expired, a protected launch can trigger a bounded network recheck at most once per minute. If speed is missing, the accuracy circle must fit within 75 m of the saved center. An enter event alone cannot grant grace. A non-mock fix must be under 30 seconds old, have accuracy of 40 m or better, have its accuracy circle inside the radius and have no reported speed over 3 m/s. Location disabled, a failed registration, uncertain readings, stale evidence and missing permission all default to strict. An exit revokes background grants. Android can delay callbacks and estimated positions can be wrong. Physical boundary detection cannot be instantaneous. Background throttling or sparse passive fixes can cause strict locking even indoors.

Only an already authenticated app can reuse a grant. The timer starts at departure and adds 500 ms to each finite duration, including “On leaving”. “Until screen off” stays valid only with continuous trusted evidence. Screen off clears all grants. Location never bypasses Android authentication or extends a missed deadline.

## Verification on Galaxy hardware

No device was attached to the build host. The following checks remain pending.

- Open an app's settings inside ROCK. Expand notifications and Quick Settings, show a permission dialog or system popup, and abort an upward gesture. Check for no new prompt and unchanged navigation. Complete Home, Recents and app switches and verify one new prompt on return and restored navigation. Repeat in split screen and with the monitor disabled.
- A pause alone leaves management open. A stop closes it immediately. In multi-window, losing top-resumed status starts a 150 ms handoff timer cancelled by resumption. One UI versions can differ in which activities stop in Recents. ROCK cannot cover every visible third-party window or guarantee that an accessibility event precedes its first frame.
- Exercise repeated launches with no location, then inside each place, outside, near the boundary, during a delayed exit, with approximate permission, after revocation and with location disabled. Verify screen off, Lock all, biometric cancellation, strong-only enforcement, credential fallback and PIN retry limits.
- On the debug build run `adb logcat -s RockTiming:D`. Compare 20 repeated protected launches and 10 cold launches after restarting the protected app and ensuring the monitor is connected. Record median and p95 separately. Timing starts at the engine's foreground observation and ends after the authentication request. It excludes system event delivery and does not measure the biometric sheet's first visible frame. Use an external camera for that interval. No on-device timing numbers are claimed here.

## Published preview verification

[GitHub Actions](https://github.com/suryaprabhaz/samsung-applock/actions/runs/52907939435) built the debug and optimized release APKs. All 29 JVM tests passed locally. Lint reported zero errors and seven version suggestions. The downloaded debug preview matched the published SHA-256 checksum. Android's apksigner verified its signature and aapt confirmed package `com.rizz.rock`, version 1.4.0, code 5.

The preview certificate SHA-256 is `325da6a890aaed4a3e0837571a19b5ba08cd4f4ddef09544f8129a40044f71bc`. It differs from v1.3.0. Keep your current installation if you need to preserve rules. Future in-place updates require the same signing identity.
