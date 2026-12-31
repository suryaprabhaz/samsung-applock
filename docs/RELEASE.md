## ROCK 1.4.0 preview

- ROCK stays open through pause-only interruptions. Returning after a full departure requires authentication and restores the previous screen.
- Protected apps request Android authentication sooner. Package labels load in the background and the monitor caches the active keyboard.
- Optional Home and Hostel grace adds half a second to finite relock timers. Without fresh, accurate location, apps relock immediately on departure. Location alone never unlocks an app.

[Setup, privacy and device testing](https://github.com/suryaprabhaz/samsung-applock/blob/v1.4.0/docs/ROCK-1.4.md). Android 10 or later. Galaxy hardware checks and real prompt latency measurements are pending.

**Check the signing certificate before installing.** Android blocks updates from a different signer. Uninstalling erases all rules and settings. Keep the existing installation if you need to preserve them.
