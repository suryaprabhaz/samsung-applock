![rock](docs/rock.svg)

[![Android build](https://github.com/suryaprabhaz/samsung-applock/actions/workflows/android-build.yml/badge.svg)](https://github.com/suryaprabhaz/samsung-applock/actions/workflows/android-build.yml)
[![Release](https://img.shields.io/github/v/release/suryaprabhaz/samsung-applock?include_prereleases)](https://github.com/suryaprabhaz/samsung-applock/releases)
![Android](https://img.shields.io/badge/Android-10%2B-32363b)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-525862)
[![License](https://img.shields.io/badge/license-reserved-555)](LICENSE)

# rock for Android

rock adds a local authentication screen when you open selected apps. Use it for casual privacy on a trusted phone. Android may show app content before rock can respond. For stronger isolation use an OS-managed private profile.

**ROCK v1.4.6 · versionCode 11** — [Download CI build artifacts](https://github.com/suryaprabhaz/samsung-applock/actions/runs/53158626805) · [Latest official signed release](https://github.com/suryaprabhaz/samsung-applock/releases) · [Installation](docs/INSTALLATION.md) · [Security and test results](docs/ROCK-1.4.4.md)

**The v1.4.6 main-branch build passed unit tests, lint, debug/release assembly and package checks.** The CI artifact contains a debug-signed APK and an unsigned release APK. The unsigned APK is not installable until signed with the project's original release key. Do not use the debug APK to update an existing installation: its certificate differs. The last published signed release remains v1.4.5 until v1.4.6 is signed and published.

**Update directly from the official v1.4.2, v1.4.3, v1.4.4 or v1.4.5 release.** Previews before 1.4.2 require a fresh install. Version 1.4.2 starts a new signing identity. Android rejects in-place updates across the older certificates. Removing a previous installation erases its settings, profiles and PIN. Keep the existing copy if you need its data.

## 1.4.6

- Ignore repeated protected-app window events when the current session is already settled, reducing unnecessary relock/authentication loops during resize, multi-window and popup transitions. Recovery remains enabled when a challenge or gate is no longer present.
- Extend the split-screen management handoff window from 150 ms to 1200 ms and track top-resumed state before completing the handoff.
- If an authentication challenge expires while it is still the active request, re-arm that same challenge so the user can retry instead of being stranded on an expired-session state. Stale challenge requests remain rejected.
- Add regression coverage for repeated same-package events.
- Increment Android version metadata to versionCode 11 / versionName 1.4.6.

## 1.4.5

Android authentication now appears over a plain black backdrop. The lock screen keeps the protected app hidden and shows retry and PIN controls when available.

## 1.4.4

- **Security → Monitoring → Rapid switch recovery** can double-check fast app switches. This optional feature needs Android Usage Access. ROCK reads up to four seconds of recent events locally and discards them. Without it, Android can miss fast switches, especially on Android 12.
- Security and app settings explain when your timer is active. Outside a confirmed Home or Hostel, relocking is immediate.
- Encrypted configuration loads off the UI thread. The monitor rechecks the current request before retrying a missed launch.
- **Settings → Updates → Background alerts** optionally checks for new releases about every six hours. Android may delay checks.

## 1.4.3

- Open **Apps → a protected app → Authentication**. Choose **Standard**, **Strong biometrics only** or **Face or fingerprint** separately for each app and profile. Existing choices stay in place.
- **Face or fingerprint** accepts Class 2 and stronger biometrics, which can be less secure. Android decides which sensors it offers. A phone that unlocks with your face may offer only fingerprints to apps. For sensitive apps, choose **Strong biometrics only**. Both biometric-only options disable PIN and device credential fallback for that app.
- Tap the **Support** QR to open a UPI app for `rizzzuu@ybl`. Enter an amount there, check the recipient and confirm in the payment app. Scanning still works.

## 1.4.2

- Restore the current screen after verification. Filter duplicate windows and start biometric authentication before composing the lock UI.
- Confirm [Home and Hostel](docs/ROCK-1.4.md) with a fresh indoor or outdoor location. Unknown locations use strict relocking.
- Keep the last saved rules in memory if writing the encrypted vault fails. Recheck downloaded APKs before installation.

## 1.4.1 preview

- Check GitHub manually without waiting for the automatic check.
- See a popup on unlocked screens when a new update is available.
- Get a clear warning when Android cannot update an installation because the signing key changed.

## 1.4.0 preview

- Pause-only interruptions keep ROCK open. A full departure closes management access.
- Protected apps request system authentication on resume and load labels asynchronously.
- Optional Home and Hostel grace requires precise background permission and a fresh location fix.

## 1.3.0 preview

- Returning from Recents requires Android verification and restores your screen, search and scroll position. Closing the task or killing the process can reset navigation.
- Apps refreshes on resume and on live package changes. The filter icon offers priority or alphabetical order and user or system app filters.
- **Security → Lock profiles** switches between Personal, Work and Travel. First use copies your current rules. Changing profiles requires Android verification and ends existing grants. The PIN, theme and optional history are shared.
- **Security → Payment apps** explains conflicts and lets you turn off all rock monitoring after verification. Re-enable it manually in Android Accessibility when ready. No payment compatibility guarantee.
- **Settings → Appearance** includes three rock launcher icons. Android launchers may refresh slowly or remove a pinned shortcut.
- **Settings → Support rock** offers a scannable UPI address, reviewed one-time payment, share sheet and creator links. Verify settlement in your UPI app.
- All three profiles and all launcher icons are free in this build. No paid entitlements, ad inventory or automatic renewals. See [support and pricing](docs/SUPPORT.md), [audit findings](docs/AUDIT.md) and [test evidence](docs/VERIFICATION.md).

## Existing features

- Open rock to bring up Android authentication directly. After verification, a short introduction appears once per version. Replay it in Settings.
- Apps appears first. Search by name or package ID. Use All, Locked or Unlocked. Long-press an app for bulk selection.
- The list puts locked apps first, then weighs local name and package hints and optional recent history. Ranking never uses Usage Access or app contents. No category labels are shown.
- An optional numeric keypad unlocks protected apps using your rock PIN. Only Android verification can open management settings.
- Use Settings for a voluntary UPI tip, email suggestions and updates. See [update security](SECURITY.md) and [installation guidance](docs/INSTALLATION.md).

## Updates

Versions older than 1.2.0 require a manual update. The GitHub edition checks for newer published releases after unlocking and hourly while it stays open. Manual checks bypass the one-hour cache. A dialog appears on any unlocked screen outside Updates. Reminders and skips apply only to the version shown. Automatic checks and previews are on by default. Auto-download is off by default. Change these in **Settings → Updates**. The release must have a new version and a compatible signing certificate. A commit on its own will not trigger an update. Android asks for confirmation to finish installation. Honor device restrictions.

## Set up

1. Enable a secure screen lock and optionally enroll a strong biometric. Download the APK, compare its SHA-256 with the published checksum and open it in Android's installer. Review any install-source warnings. Honor device policy.
2. Open rock, verify your identity, then open **Security → Monitoring → Accessibility**. Read the disclosure before enabling rock. If Android marks it restricted, review [Google's guidance](https://support.google.com/android/answer/12623953) and proceed only if you trust the build. No draw-over permission is needed.
3. Return to rock and verify again. Check for **Connected** under Security. Under **Apps**, toggle a nonessential app. Tap its name to choose authentication and a grace period. Test the app, Home, and reopening. Swipe option rows horizontally to see more choices.
4. Under **Authentication**, optionally add a separate 6–16 digit PIN for standard apps. Device verification always controls PIN changes. **Lock now** revokes grants without changing the list.
5. On Galaxy devices, inspect **Settings → Battery → Background usage limits** if rock stops responding. Check sleeping and deep sleeping apps. See [Samsung's guidance](https://developer.samsung.com/mobile/app-management.html). Menu names vary. Auto Blocker or administrator policies can prevent installation. No One UI build has been verified.

To stop rock, switch its accessibility service off, or uninstall. See [Privacy](PRIVACY.md), [Security](SECURITY.md), [threat model](docs/THREAT_MODEL.md) and [compatibility](docs/COMPATIBILITY.md). rock's sensitive windows use FLAG_SECURE. Screenshots are omitted to respect that protection.

## How it works

~~~mermaid
flowchart LR
    A[Window package] --> B[Monitor]
    B --> C{Session engine}
    C -->|Locked| D[Secure activity]
    D --> E[Android prompt or rock PIN]
    E -->|Matching request| C
    F[Compose settings] --> G[Keystore encrypted vault]
    G --> B
    H[Screen off or policy change] -->|Invalidate| C
~~~

Sessions live in memory. Immediate relock is the default. [Home and Hostel](docs/ROCK-1.4.md) require explicit Android permission and local setup. Timed grace only applies with fresh trusted location and adds 500 ms from departure. Screen off clears even unlimited grants. The monitor cannot secure another app's task snapshot, notifications, widgets, split screen, picture-in-picture or other profiles. See [architecture decisions](docs/ARCHITECTURE_DECISIONS.md).

## Build

Open this folder in a compatible Android Studio or use JDK 17, Android SDK platform 37.0 and Build Tools 36.0.0 and 37.0.0. Set ANDROID_HOME. The Gradle 9.3.1 wrapper runs AGP 9.1.1, Kotlin, Compose Material 3 and AndroidX Biometric 1.4.0.

~~~sh
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
./gradlew connectedDebugAndroidTest
~~~

Use gradlew.bat on Windows. Run connected tests only on a disposable emulator. They install and remove the test app. APKs are under app/build/outputs/apk. The release variant is unsigned until signing. See [publishing](docs/SIGNING.md), [notices](NOTICE.md) and [contributing](CONTRIBUTING.md).
