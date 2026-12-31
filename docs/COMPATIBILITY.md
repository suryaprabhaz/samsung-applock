# Compatibility

All rows are within the declared manifest range. One APK was compiled against 37. Target SDK does not imply runtime verification. The cover column includes accessibility detection and background activity launch.

|Android|API|Installation|Cover|Native authentication|
|---|---|---|---|---|
|10|29|NOT TESTED|NOT TESTED|STATICALLY REVIEWED, separate credential intent|
|11|30|NOT TESTED|NOT TESTED|NOT TESTED|
|12|31|AOSP emulator, 8 tests passed|NOT TESTED|NOT TESTED|
|12L|32|AOSP emulator, 8 tests passed|NOT TESTED|NOT TESTED|
|13|33|AOSP emulator, 8 tests passed|NOT TESTED|NOT TESTED|
|14|34|AOSP emulator, 8 tests passed|NOT TESTED|NOT TESTED|
|15|35|AOSP emulator, 8 tests passed|NOT TESTED|NOT TESTED|
|16|36.1|VERIFIED ON EMULATOR|VERIFIED ON EMULATOR|VERIFIED ON EMULATOR|
|17|37|VERIFIED ON EMULATOR|Clock, launcher and notification|System PIN, no enrolled fingerprint|

[GitHub device matrix](https://github.com/suryaprabhaz/samsung-applock/actions/runs/52873643125) ran the debug instrumentation suite on each API from 31 through 35. These are installation, storage, QR, payment-state and updater checks. Authentication and cover interaction were tested separately on API 36.1 and API 37. No physical Samsung firmware was connected.

All rows share the [limitations](THREAT_MODEL.md). Android 13+ can restrict sideloaded accessibility services. Android 14+ background launch rules and OEM management need separate verification. The service relies on Android delivering an event and permitting an activity start.
