# rock 1.2.0 • release checks

Test setup used an isolated Google Play x86_64 Android 16 API 36.1 emulator. No physical Galaxy or One UI build was connected. The first software-rendered session exited unexpectedly. Tests resumed with host rendering. No screenshot restrictions were changed.

|Check|Evidence|
|---|---|
|Gradle|Debug APK, optimized release and instrumentation package built. Lint had zero errors and six version suggestions.|
|JVM tests|19 passed covering sessions, PIN delays, transient windows, priority ranking and numeric version comparison.|
|Android tests|5 passed covering the encrypted PIN path, donation URI, release selection, malformed assets and rejection of the installed version.|
|Manager|The native prompt appeared on launch. Cancellation showed Try again. A virtual fingerprint opened the intro. Enter rock revealed a single ranked list with the existing Clock rule first. The next authenticated launch skipped the intro.|
|Protected app|The optimized preview opened Android authentication over Clock. Fingerprint success returned to Clock and leaving via Home caused a fresh prompt. The new keypad opened Clock with the existing rock PIN on the development build.|
|Donation|The ₹250 review showed the intended UPI ID. Cancelled without sending money.|
|Updates|The emulator queried the live GitHub release list from Settings. The client excluded older tags. Installation requires matching signatures and Android confirmation.|
|Preview signing|Version 1.2.0 (3), com.rizz.rock, API 29–37 manifest minimum and target. R8 optimized, original Android debug certificate. See the release SHA256SUMS.txt.|

Checks are specific to the exercised flows. Real bank transfer, Samsung sensors, Galaxy background behavior, physical-device Play Protect decisions, other OS versions, split-screen and comprehensive accessibility/large-font testing remain unverified. See the [installation guide](INSTALLATION.md) and [security model](../SECURITY.md).
