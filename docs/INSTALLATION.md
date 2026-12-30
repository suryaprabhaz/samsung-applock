# Installation and Play Protect

Package com.rizz.rock, version code 2, target 37, minimum 29. The optimized preview uses the v1.0.0 Android debug certificate for upgrade compatibility. The APK has no internet, SMS, contacts, notification listener, package-wide query, or application overlay permission.

The manifest declares a system-bound accessibility service with BIND_ACCESSIBILITY_SERVICE. The user explicitly enables it in Android Settings. Window-state events provide package identity and window type for the unlock policy. Screen retrieval is disabled and the service does not perform gestures. Removing it would remove automatic app-open detection. This is a privacy utility, not a disability assistance tool.

A valid signature does not clear a Play Protect warning. In some markets Google blocks web-downloaded apps requesting sensitive access. Leave protections enabled. Read [Google's warning-specific guidance and appeal instructions](https://developers.google.com/android/play-protect/warning-dev-guidance). If an app is incorrectly classified, the publisher can submit the APK URL, signature, SHA-256 and actual warning for review. An appeal may not resolve distribution restrictions. An authorized store release requires an owner-controlled signing identity, developer enrollment, privacy and accessibility declarations, compliance review and store approval. The unsigned bundle is a build input only.

## Comparison with One UI

[Samsung confirmed individual App Lock in its 9.5 beta](https://news.samsung.com/in/samsung-begins-one-ui-9-5-beta-program). [SamMobile reports](https://www.sammobile.com/news/samsung-one-ui-9-vs-one-ui-9-5-changes-features/) OS integrations such as widget removal and Privacy Display. rock can open Android's per-app notification controls but cannot suppress other apps' widgets, protect Recents, or force a hardware privacy display. Instead it provides immediate or timed per-app relocking, optional strong-only rules, local history and manual session clearing. Quick Settings clears grants. A new window event may be needed to show the cover.
