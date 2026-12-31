## ROCK 1.4.4

Install over the official 1.4.2 or 1.4.3 APK to keep your rules, profiles and PIN. Earlier previews use different keys. Uninstalling erases local data.

- **Security → Monitoring → Rapid switch recovery** can double-check fast app switches. This optional feature needs Android Usage Access. ROCK reads up to four seconds of recent events locally and discards them. Without it, Android can miss fast switches, especially on Android 12.
- ROCK loads encrypted settings off the UI thread. Monitoring checks the latest observed app when rules finish loading. During rapid switches, delayed launch requests are checked against the current app.
- Security and individual app settings show the effective relock time. Outside a confirmed Home or Hostel, ROCK locks immediately on departure. When location evidence expires, ROCK can request a limited network location refresh on a protected launch.
- Under **Settings → Updates**, enable **Background alerts** for optional release notifications. Android schedules checks roughly every six hours when online and battery permits. Background checks only read release information. You still approve installation.
- Returning users go directly to their existing screens after unlocking.

After installing, check **Security → Monitoring**. Android controls event delivery and service recovery. A third-party lock cannot guarantee zero exposure while apps switch. Physical Samsung A36 testing is still needed. See [installation](https://github.com/suryaprabhaz/samsung-applock/blob/main/docs/INSTALLATION.md) and [privacy](https://github.com/suryaprabhaz/samsung-applock/blob/main/PRIVACY.md).
