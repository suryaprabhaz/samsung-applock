# Installation and Play Protect

Package com.rizz.rock, version code 10, target 37, minimum 29. Version 1.4.5 uses the same signing certificate as 1.4.2. Every preview before 1.4.2 requires a fresh install. Removing an existing installation erases its private data. Keep the old installation if that data is needed. The GitHub edition uses INTERNET for releases and REQUEST_INSTALL_PACKAGES for the Android installer. Optional background alerts use ACCESS_NETWORK_STATE, RECEIVE_BOOT_COMPLETED and POST_NOTIFICATIONS. Android can delay periodic work or suspend the service. No SMS, contacts, notification listener, package-wide query, or application overlay access is requested.

The manifest declares a system-bound accessibility service with BIND_ACCESSIBILITY_SERVICE. The user explicitly enables it in Android Settings. Window-state events provide package identity and window type for the unlock policy. Screen retrieval is disabled and the service does not perform gestures. Removing it would remove automatic app-open detection. This is a privacy utility, not a disability assistance tool.

A valid signature does not clear a Play Protect warning. In some markets Google blocks web-downloaded apps requesting sensitive access. Leave protections enabled. Read [Google's warning-specific guidance and appeal instructions](https://developers.google.com/android/play-protect/warning-dev-guidance). If an app is incorrectly classified, the publisher can submit the APK URL, signature, SHA-256 and actual warning for review. An appeal may not resolve distribution restrictions. An authorized store release requires an owner-controlled signing identity, developer enrollment, privacy and accessibility declarations, compliance review and store approval. A store edition needs its own policy review and should use the store’s update mechanism.

## Comparison with One UI

[Samsung confirmed individual App Lock in its 9.5 beta](https://news.samsung.com/in/samsung-begins-one-ui-9-5-beta-program). [SamMobile reports](https://www.sammobile.com/news/samsung-one-ui-9-vs-one-ui-9-5-changes-features/) OS integrations such as widget removal and Privacy Display. rock can open Android's per-app notification controls but cannot suppress other apps' widgets, protect Recents, or force a hardware privacy display. Instead it provides immediate or timed per-app relocking, optional strong-only rules, local history and manual session clearing. Quick Settings clears grants. A new window event may be needed to show the cover.

## Install 1.4.5

Download the release APK and SHA256SUMS.txt together. Check the APK digest with `sha256sum -c SHA256SUMS.txt` or `Get-FileHash` on Windows. Verify the [certificate](SIGNING.md) using Android SDK apksigner. Open the APK and confirm installation. Enable ROCK in Android Settings → Accessibility. Check Security → Monitoring, set rules, and test a nonessential app before relying on them. Optional location setup is described in [Home and Hostel](ROCK-1.4.md).

## Rapid switch recovery

Open Security → Monitoring → Rapid switch recovery to review Android Usage Access. This optional permission lets ROCK check recent foreground events when Android misses an app switch. It is broader than the four-second check ROCK uses. You can turn it off on the same Android screen. Try a few quick switches with a nonessential protected app. Keep app-level security enabled, especially for banking and payments.

## Updating from 1.4.2

Use Settings → Updates → Check for updates on 1.4.2 or later, or select the APK from the matching GitHub release. Compare checksums and keep the original signing identity. Android confirmation is always required. The existing com.rizz.rock package, encrypted rules and optional PIN are retained on a compatible upgrade. After the update, confirm that Android still shows the rock accessibility service as connected. If your launcher removes the old shortcut, add rock again from the app drawer.

Do not disable Play Protect. If installation is blocked, use the official review process above. A sideloaded build cannot guarantee acceptance by Android, Samsung or a managed device.
