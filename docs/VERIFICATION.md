# rock 1.3.0 verification

## Environment and scope

The main device was a disposable x86_64 Android 16 API 36.1 Google Play emulator. The results below cover successive 1.3 development and optimized builds. Android UI checks used the system test fingerprint, emulator credential, foreground window reports, package inventory and accessibility labels. The UI hierarchy tool can temporarily suspend accessibility services. Protected-launch tests used window focus without dumping that hierarchy. Secure window flags remained active.

|Check|Observed result|
|---|---|
|Build|Gradle debug and R8 release APKs, debug instrumentation package and lint tasks completed. Zero lint errors and seven available-version suggestions.|
|Unit|23 passed. Session transitions, PIN delay, version order, ranking, profile isolation, package-specific eviction and simulated frequency limits.|
|Android|8 passed. All eight passed on both API 36.1 and 37. Keystore PIN path, old configuration migration, profile serialization, donation bounds, QR decoding at 174, 348 and 457 pixels, untrusted return states and update validation.|
|Migration|Installed over 1.2.0. The existing Messages rule survived. Authenticated Work activation copied the one current rule.|
|Catalog|Installed the disposable Audit Sample, updated its name, enabled its rule, reopened details via Recents, uninstalled from Home and returned. Apps retained the search and showed no match. Reinstall showed an unlocked entry. Disabling and enabling removed and restored it while rock was visible.|
|Manager|Android prompted at launch. A simulated fingerprint restored Settings, Support and individual app details after a switch. Device PIN fallback restored the search. Force-stop followed by launcher entry required authentication.|
|Enforcement|Messages returned after fingerprint twice and prompted after Home. During overlapping navigation a prompt cancelled with the cover still present. A new launch allowed verification. Tested reboot, first unlock, quick switching and authenticated service disablement. Disabling removed rock from Android’s enabled service list.|
|Appearance|Checked light, dark and AMOLED selections. The system resolved Lagoon after a launcher change and Graphite after restoration. Reviewed QR, copy, amount selection, share and GitHub UI elements. Opened then cancelled UPI review before financial handoff.|
|Health|An optimized 1.3 candidate on the Apps screen reported 62,905 KiB PSS and 185,228 KiB RSS via dumpsys meminfo. A CPU sample rounded to 0%. The debug sample was 80,276 KiB PSS. These are isolated observations under variable host load. No meaningful per-app battery estimate was available. No rock crash in the inspected crash buffer.|
|Dependencies|OSV batch query returned no matches for 103 resolved Maven release coordinates. Dependabot alerts were disabled. The result is limited to published advisories and covered coordinates.|

## Device results

The [main Android build](https://github.com/suryaprabhaz/samsung-applock/actions/runs/52873639446) and [API 31–35 compatibility run](https://github.com/suryaprabhaz/samsung-applock/actions/runs/52873643125) passed on b421675. The first workflow attempt failed to find the emulator directory. A shared explicit AVD path fixed provisioning. The five downloaded reports contained eight tests each with no failures or skips. The same eight passed locally on APIs 36.1 and 37. That makes 56 Android executions across seven images, alongside 23 JVM tests. See [coverage by device](COMPATIBILITY.md).

## Final preview

The optimized APK is 3,852,264 bytes. Debug is 29,895,754 bytes. The optimized APK passed 16 KiB zip alignment and APK signature v3 verification. Its signing certificate matches the original 1.2.0 preview. It is a development identity. There is no production signing claim.

- APK SHA-256 `acd5949fd1aec133b08a1fcfba697aa2b7faae414f2091804042dff9ba053294`
- Certificate SHA-256 `c2a30a5aa178b5a38fd41244c34d150848dda30e48434f4332ab2b06d5d94be7`

API 36.1 installed the final optimized build in place, launched through Graphite, showed Android verification and retained the existing rule. The support page survived a Home → Recents → fingerprint cycle. The cold activity launch sample was 1,054 ms. Support PSS samples ranged from 39,640 to 101,148 KiB. These emulator samples should not be used to predict Galaxy performance.

API 37 used a fresh Google APIs x86_64 emulator. Without a screen lock, the manager directed the tester to Android security settings. After setting a disposable PIN, Android verification opened the first-run introduction. The test enabled accessibility through Android Settings, protected Clock, and observed the system prompt and return to Clock after a launcher start, an alarm intent following Clock force-stop, and a notification tapped from the shade. The notification was posted by a temporary test app with a user-approved notification permission. No such permission was added to rock. The fixture was removed. After a separate debug test run, the test package and rock uninstalled successfully.

## Published update

On a fresh API 37 installation of 1.2.0, Settings → Updates discovered the [published preview](https://github.com/suryaprabhaz/samsung-applock/releases/tag/v1.3.0) and the downloaded build reached “Verified • Ready to install.” The test installed the matching file via adb install -r. The upgrade showed the 1.3.0 intro after device verification. This did not test approval through Android’s external-source installer or remove Play Protect restrictions. PLAY AD showed its unavailable message. Cancelling the system prompt and allowing a separate attempt to expire after 90 seconds both left the manager locked. Retrying with the correct emulator PIN restored the scrolled Settings page.

## Open validation

No physical Galaxy A36 5G or One UI firmware was connected. No real payment, WhatsApp Pay interaction, reward ad or Play Billing purchase was exercised. Real payment acceptance, signed production publishing, long-duration energy and memory pressure, biometric lockout and enrollment changes, vendor sleep policies, additional notification routes and external web links, split screen, other users, large fonts, foldables and recovery after forced service interruption need further validation. See [audit](AUDIT.md), [compatibility](COMPATIBILITY.md) and [support](SUPPORT.md).

## Earlier evidence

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
