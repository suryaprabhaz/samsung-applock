# ROCK 1.4.2 security and verification report

## Scope

This is a source review and automated verification of the Android app, merged release manifest and release path. There was no connected physical device. A third-party lock cannot provide the isolation of an OS profile. A banking app may refuse service while Accessibility is active. Do not use ROCK to circumvent that check.

## Security findings and changes

|Area|Finding and treatment|Residual risk|
|---|---|---|
|Access and switching|Pause-only events keep management access. Stop revokes it. A split-screen top-activity handoff has a 150 ms cancellation window. The monitor filters pane changes and platform windows. A protected package takes precedence over an ignored keyboard package. Duplicate settled events skip power and keyguard calls.|The system chooses which events to deliver. A fully obscured task can stop even for a system interruption. Recents, widgets, other windows and notifications can show content.|
|Authentication|Only a matching live challenge may grant access. Attempts expire at 90 seconds. Strong-only rules require Android strong biometrics. The PIN job cancels when the gate stops. Failed attempts are serialized and reserved on disk before derivation. Delays start at attempt three, doubling from 5 to 640 seconds. PIN changes require Android verification.|A person who knows the device credential can change policy. A short PIN has limited entropy. Use strong-only for high-value apps.|
|Data|Keystore AES-GCM, fresh IVs, 128-bit authentication tags, private no-backup files, atomic replacement and ciphertext readback. Invalid schema values and truncated files are rejected. A missing key for an existing vault stops loading. A failed write stops the queue, invalidates sessions, restores the last confirmed snapshot in memory and blocks PIN and management changes.|Missing or invalidated keys cannot recover ciphertext. If no rules can be read, monitoring cannot protect unknown apps. The retry action leaves existing files untouched. An abrupt kill can lose pending writes.|
|Monitoring|Only Android can bind the service. Reconnection restores screen and input observers and location registration. A missed cover launch gets one bounded retry. Diagnostics distinguish enabled but disconnected from disabled. No restart loop or background watchdog.|Android and One UI control reconnection. Force stop, uninstall, disabled accessibility and battery restrictions can prevent it. Reopen ROCK, check Security → Monitoring, and review Accessibility and battery settings.|
|Safe locations|Precise and background permission are checked before grace. Entry may trigger one network fix. Exit, disabled location, stale evidence and changed permissions invalidate trust. Enrollment races a bounded network and GPS request. No location history. Location never authenticates.|Android may delay delivery. A recent position is an estimate. A missing or poor indoor fix intentionally causes immediate relocking.|
|Updates|HTTPS origins and ports are restricted. Size, SHA-256, package ID, tag, increasing code and signer are checked before cache promotion and again before installer handoff. One I/O retry and revalidation of a cached APK allow recovery. The installer requires an unlocked Updates screen.|Release metadata shares a trust boundary with GitHub. Android independently requires a matching signing identity. Losing the key blocks future in-place updates.|
|Data exposure|Management and gate windows set FLAG_SECURE and filter obscured touches. Navigation restoration saves destination, selected package and scroll position. No PIN or authentication grant is restored. Timing output is debug-only. The optional encrypted activity log can include package IDs. No biometric templates or raw screen content are collected.|Rooted devices, malicious OS changes, screen observation outside ROCK and hostile accessibility services remain out of scope.|

## Permission review

The merged manifest contains these groups. No unrestricted package inventory, usage access, overlay, alarm, boot, contact, SMS, media or notification listener permission is used.

- INTERNET supports GitHub checks and downloads. REQUEST_INSTALL_PACKAGES opens the user-confirmed Android installer.
- ACCESS_COARSE_LOCATION accompanies ACCESS_FINE_LOCATION on recent Android versions. ACCESS_BACKGROUND_LOCATION is required for optional background location evidence. Denying it preserves strict locking.
- AndroidX Biometric merges USE_BIOMETRIC and legacy USE_FINGERPRINT for compatibility. AndroidX uses the app-specific signature permission for non-exported receivers.
- BIND_ACCESSIBILITY_SERVICE and BIND_QUICK_SETTINGS_TILE are system-only binding requirements. The AndroidX profile receiver requires DUMP. The installer file provider and gate activity are private. The exported launcher always starts behind authentication.

## Validation on physical devices still needed

On a Galaxy A36 running Android 17 and a second Android phone, verify the following using test data and accounts.

1. Check cold and repeated launches, biometric cancellation, retry and PIN backoff. Compare external-camera timings for detection and first visible biometric sheet. Exercise notification shade, quick settings, permission popups, aborted swipes, Home, Recents, split screen and rotation.
2. Check page, app details, filters, profiles and scroll position on return. Confirm that authentication, pending PIN input and expired grants never return. Check installs, updates, removals and temporarily disabled packages.
3. Exercise indoor Home and Hostel registration, delayed entry and exit, revoked permissions, screen off, battery restrictions, reboot and service reconnection.
4. Use a non-financial WhatsApp screen first. Check entry to WhatsApp Pay without initiating a transaction. Payment screens within WhatsApp share a package and may not cause a separate challenge. Test each bank's own policy and stop if it refuses access. No payment, bank or Samsung compatibility claim is made.
5. Verify installation from a trusted copy and Android installer cancellation and retry. Confirm that settings survive an update signed with the same key. Earlier public previews have different keys.

## Verification evidence

The [app changes](https://github.com/suryaprabhaz/samsung-applock/commit/38ad7a6f7ff42461d577d8543e62389799c1f675) passed 39 JVM tests. Local Gradle tasks built debug, instrumentation and R8 release APKs. Lint found no errors, eight version notices and one version-catalog suggestion. The live updater selected the 1.4.1 preview for an older preview-enabled installation, excluded previews from the stable channel, and matched the downloaded APK size and digest. No installer confirmation was automated.

Three disposable Android emulators used development builds of 1.4.1 and 1.4.2 signed by the same test key. The test seeded and re-read a complete configuration containing Personal, Work and Travel rules, strong-only selection, timers, theme, retention settings and two synthetic place centers before installation, after replacement and after reboot. These checks do not imply interoperability of the public preview certificates. The encrypted file test also rejected a modified authentication tag and truncated ciphertext.

A rapid-switch stress run observed a missed sixth cover on the API 37 emulator. On API 31 and 35 the runner queried the timing log as soon as the task manager reported a resumed cover, before the final prompt request was recorded. A second test waits for the Home activity and authentication request between launches. It cannot rule out missed events during overlapping gestures. See the [original run](https://github.com/suryaprabhaz/samsung-applock/actions/runs/52922495196) and [synchronized launch checks](https://github.com/suryaprabhaz/samsung-applock/actions/runs/52923305798).

## Synchronized test results

All three jobs passed the upgrade, post-reboot, launch and instrumentation steps. The fixture was a separate, empty Android activity under a protected rule. Each run alternated three force-stopped target launches with three warm launches. Notification shade and Quick Settings were expanded and collapsed on the first launch. The test required six covers and six request records. It did not enroll a biometric or assert a real fingerprint match.

|AOSP emulator|Cold target, ms|Warm target, ms|Median across all six, ms|
|---|---|---|---|
|Android 12 (API 31)|716, 338, 180|508, 970, 241|423|
|Android 15 (API 35)|863, 260, 327|480, 1418, 231|403.5|
|Android 17 (API 37)|424, 391, 278|1749, 950, 711|567.5|

Times measure debug-build detection to submission of the AndroidX prompt request on shared CI hosts. Target process cold starts differ from cold starts of the ROCK monitor. System event delivery, sensor response and actual sheet rendering are outside this measurement. The 1,749 ms maximum warrants follow-up. There is no controlled baseline or measured speedup on physical hardware.

## Publication check

The [stable release](https://github.com/suryaprabhaz/samsung-applock/releases/tag/v1.4.2) contains the signed optimized APK and SHA256SUMS.txt. A fresh download matched the original signed bytes, passed archive checks, and verified as com.rizz.rock 1.4.2 (7) with the pinned release certificate. The updater's live feed and download code selected 1.4.2 with previews enabled or disabled for a simulated older version, returned no newer version for 1.4.2, and matched the size and digest. Signature matching and Android approval still apply. Earlier public previews cannot upgrade in place.
