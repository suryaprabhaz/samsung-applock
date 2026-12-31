# ROCK 1.4.4 verification

## How to interpret the results

The Android build job runs JVM tests, lint, debug and optimized builds. The emulator job installs the previous debug APK, seeds an encrypted test profile with both biometric modes, upgrades with the same debug key, checks the stored configuration, reboots and checks again. This exercises persistence independently of the release signer check.

With Usage Access off, six launches alternate between cold and warm target processes. The test opens notification shade and Quick Settings during a lock challenge. Each launch must produce exactly one prompt request. With optional Usage Access enabled, three more bursts each request four Home and app pairs through ActivityManager without pausing between starts. The lock screen must be on top after every burst and remain there on a second sample. The test cannot establish coverage for every intermediate frame.

An [early test](https://github.com/suryaprabhaz/samsung-applock/actions/runs/52961838934) failed on Android 12 and 15. A [follow-up](https://github.com/suryaprabhaz/samsung-applock/actions/runs/52962755542) confirmed that Android 12 could leave the fixture foreground after a prompt request. The monitor now handles both a target that returns before the cover stops and an immediately displaced cover. Recovery checks the current challenge and allows queued navigation to cancel a retry. It cannot compensate for every missing Android event.

A [later run without Usage Access](https://github.com/suryaprabhaz/samsung-applock/actions/runs/52965866173) still missed the final Android 12 window after Home. This remains a limitation of the default configuration. The optional recovery path checks only recent foreground state and can issue a new challenge. It cannot grant access or enable an accessibility service that Android has disabled.

## Physical device checks still required

On a Galaxy A36, test gestures, permission dialogs, biometric cancellation, true split-screen handoffs, enrollment changes, sleep restrictions and service recovery. Verify Home and Hostel with location turned off, intermittent indoor signal and delayed geofence exits. Check opt-in update alerts across reboot with notification permission allowed and denied. No emulator result establishes real sensor performance or compatibility with payment apps.

ROCK monitors package-level window events. It does not have OS-level control over other tasks. Event delivery, task scheduling and Android background launch restrictions can delay or prevent a cover. Retain the target application's own security protections.

## Release candidate results

The [build and lint run](https://github.com/suryaprabhaz/samsung-applock/actions/runs/52967067381) and [emulator run](https://github.com/suryaprabhaz/samsung-applock/actions/runs/52967067495) passed. All 50 local JVM tests passed. The same-key upgrade, reboot, six ordinary launches and three rapid bursts passed on each emulator with the permissions described above.

| Android | [1.4.3 median](https://github.com/suryaprabhaz/samsung-applock/actions/runs/52957888874) | 1.4.4 median | 1.4.4 range |
|---|---:|---:|---:|
| 12 | 458 ms | 304 ms | 104–523 ms |
| 15 | 471.5 ms | 452.5 ms | 206–877 ms |
| 17 | 522.5 ms | 430.5 ms | 260–1,304 ms |

Six debug samples per Android version measure detection to AndroidX prompt request. Shared runner load varies. These small samples cannot predict the time to a visible biometric sheet on a physical phone. The longest observed request was slower than in the previous run.
