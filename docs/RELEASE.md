## ROCK 1.4.2

**Fresh installation required for previous previews.** Android cannot update an earlier signing identity in place. Uninstalling deletes your rules, profiles, PIN and history. Keep your old installation if you need that data. Future compatible releases must use this signing key.

- The lock service filters duplicate window events and retries a missing cover once. Android authentication starts before the lock screen composes its content.
- PIN attempts run one at a time. Expired attempts cannot grant access. A storage failure pauses changes and PIN access.
- App lists handle rapid package changes. ROCK restores the current destination and scroll position behind authentication when Android retains the task state.
- Home and Hostel can use an accurate network location indoors. They fall back to strict locking when evidence is stale or uncertain.
- Downloads retry once on an I/O failure. ROCK verifies the APK before replacing the cached file and again before installation.

Download the APK and SHA256SUMS.txt. Compare the SHA-256, open the APK, then enable ROCK in Android Accessibility and verify the connection. Keep Android security protections enabled. See [installation and update instructions](https://github.com/suryaprabhaz/samsung-applock/blob/main/docs/INSTALLATION.md) and [verification limits](https://github.com/suryaprabhaz/samsung-applock/blob/main/docs/ROCK-1.4.2.md).

Testing on a physical Galaxy A36, WhatsApp Pay and banking apps remains pending. The synchronized Android 12, 15 and 17 emulator tests passed. Android can delay events or suspend monitoring. A rapid app switch on an Android 17 emulator left a protected test app visible on one launch. ROCK cannot enforce another app's own security policy.

APK SHA-256

`64b247d07bce4aa0e17b74c2b14a6566a7f37a8cc095f11f239e15879993094f`

Release certificate SHA-256

`fcc802998925a0aa0e894d82aad8702241a8088d72abf8c09332353ab9f1b61f`
