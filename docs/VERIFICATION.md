# rock 1.1.0 verification

The v1.0.0 optimized preview was present before installing v1.1.0 on the isolated Android 16 API 36.1 Google Play x86_64 test emulator. The upgrade retained the Clock rule, PIN and AMOLED choice. The system reported the service bound with zero view capabilities. The optimized APK has the rock launcher label and package com.rizz.rock.

|Check|Result|
|---|---|
|Debug and optimized APKs, Android App Bundle|PASS|
|Unit tests|PASS 14 including Samsung window transitions, duplicate callbacks, grace periods, retry and reset|
|Lint|PASS 0 errors, 9 update or Kotlin style warnings|
|Android instrumentation|PASS 2 tests including encrypted PIN verification and UPI route validation. No funds sent.|
|Native authentication|PASS five consecutive cycles of Home, Clock, Android biometric prompt, enrolled virtual fingerprint and return to the same Clock window with immediate relock. Cancellation left the lock screen. Reopening and using the existing PIN also returned to Clock.|
|Settings and donation|PASS navigated floating controls and selected ₹250. Confirmed the expected recipient in review and cancelled. No bank, payment provider or email delivery was tested.|
|Physical Galaxy, other API levels, Play Protect approval|NOT TESTED. No phone was connected. The specific device failure could not be reproduced directly.|

Visual evaluation is limited by secure windows. No screenshot protections were disabled. Before production verify physical fingerprint, keyboard transitions, notifications, split screen, background limits, large fonts, Quick Settings and reboot on the A36. Check the package against the warning shown by Play Protect. See [installation notes](INSTALLATION.md).
