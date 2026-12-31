# Compatibility

All rows are within the declared manifest range. One APK was compiled against 37. Target SDK does not imply runtime verification. The cover column includes accessibility detection and background activity launch.

|Android|API|Installation|Cover|Native authentication|
|---|---|---|---|---|
|10|29|NOT TESTED|NOT TESTED|STATICALLY REVIEWED, separate credential intent|
|11|30|NOT TESTED|NOT TESTED|NOT TESTED|
|12|31|NOT TESTED|NOT TESTED|NOT TESTED|
|12L|32|NOT TESTED|NOT TESTED|NOT TESTED|
|13|33|NOT TESTED|NOT TESTED|NOT TESTED|
|14|34|NOT TESTED|NOT TESTED|NOT TESTED|
|15|35|NOT TESTED|NOT TESTED|NOT TESTED|
|16|36.1|VERIFIED ON EMULATOR|VERIFIED ON EMULATOR|VERIFIED ON EMULATOR|
|17|37|VERIFIED ON EMULATOR|Clock, launcher and notification|System PIN, no enrolled fingerprint|

All rows share the [limitations](THREAT_MODEL.md). Android 13+ can restrict sideloaded accessibility services. Android 14+ background launch rules and OEM management need separate verification. The service relies on Android delivering an event and permitting an activity start.
