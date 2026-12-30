# v1.0.0 preview evidence

Windows 11, Ryzen 7 8845HS, Temurin 17.0.19. Android SDK 37.0. A separate Pixel 6 profile ran the Google Play x86_64 Android 16 API 36.1 image under WHPX. The connected USB device was unauthorized and later absent. Android Studio was not located. CLI project configuration and builds passed.

|Check|Result|
|---|---|
|Gradle tests, Android lint, debug, optimized release, connectedDebugAndroidTest|PASS in a combined 125-task run. 11 JVM tests, 1 connected test. Lint had 0 errors and 8 warnings including version and style suggestions.|
|Storage and PIN|PASS on emulator. Set a PIN after system verification, dismissed the native prompt and opened Clock with the PIN on a development build. Instrumentation exercised derivation, wrong and right attempts and encrypted writes.|
|Device credential|PASS on development build before fingerprint enrollment. A keyboard transition initially invalidated the challenge. The active keyboard is now ignored.|
|Optimized preview|PASS clean install, cold start, onboarding, accessibility approval, dashboard and Clock selection. Android prompt remained after an unregistered virtual finger. Enrolled virtual finger opened Clock. Home and reopening triggered another prompt. Cancellation left the cover. Home then reopening a cancelled task prompted again. Screen off and keyguard unlock prompted again.|
|Performance sample|One cold launch measured 916 ms by am start -W. One post-unlock dumpsys sample showed 26,389 KB total PSS. Neither value is a benchmark for Samsung.|
|Unverified|Physical fingerprint, One UI, other OS versions, all themes visually, long-term OEM background behavior, reboot, multi-window, notification links, exhaustive race and storage fault testing.|

Reports after running locally under app/build/reports are tests/testDebugUnitTest/index.html, androidTests/connected/debug/index.html and lint-results-debug.html. No private device logs are published. The SHA-256 file identifies the optimized APK tested.

## Continue verification
On an authorized A36 install the preview, verify monitoring and test two apps, wrong fingerprint, PIN lockout across process restart, cancellation, Home, recents, screen off, notifications, split screen, accessibility revocation, reboot and battery restrictions. Repeat with large fonts, TalkBack, landscape and all themes. Measure exposure before treating the device as supported. Repeat on API 29 and 37 and check Android 10 credential recovery. Use a privately controlled release key for production.
