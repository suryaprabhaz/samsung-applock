# 1.4.3

- Choose Standard, Strong biometrics only, or Face or fingerprint per protected app and profile. Existing rules stay unchanged. Face support depends on Android and may allow less secure Class 2 biometrics.
- Tap the Support QR to open a UPI app with the amount left blank. The existing amount picker remains available.
- Update directly from the official 1.4.2 release with the same signing certificate.

# 1.4.2

**Fresh installation required for previous previews.** Android cannot update an earlier signing identity in place. Uninstalling deletes your rules, profiles, PIN and history. Keep your old installation if you need that data. Future compatible releases must use this signing key.

- The lock service filters duplicate window events and retries a missing cover once. Android authentication starts before the lock screen composes its content.
- PIN attempts run one at a time. Expired attempts cannot grant access. A storage failure pauses changes and PIN access.
- App lists handle rapid package changes. ROCK restores the current destination and scroll position behind authentication when Android retains the task state.
- Home and Hostel can use an accurate network location indoors. They fall back to strict locking when evidence is stale or uncertain.
- Downloads retry once on an I/O failure. ROCK verifies the APK before replacing the cached file and again before installation.

# 1.4.0 preview

- ROCK stays open through pause-only interruptions. Returning after a full departure requires authentication and restores the previous screen.
- Protected apps request Android authentication sooner. Package labels load in the background and the monitor caches the active keyboard.
- Optional Home and Hostel grace adds half a second to finite relock timers. Without fresh, accurate location, apps relock immediately on departure. Location alone never unlocks an app.

# 1.3.0 preview

- Refresh the launcher catalog on resume and package changes. Keep rules for disabled apps and remove confirmed uninstalls across profiles.
- Restore the prior screen behind fresh system authentication. Reject expired callbacks and filter obscured touches.
- Add three independent lock profiles, launcher colors, sorting and app-source filters.
- Add an authenticated option to stop monitoring for payment compatibility.
- Rebuild Support around a verified QR payload, reviewed UPI handoff, sharing and GitHub. No billing or ad delivery is enabled.

# 1.2.0 preview
Automatic Android authentication, ranked app list, metallic padlock, three-tab navigation, animated update intro, PIN keypad, redesigned support flow and verified GitHub updates.

# 1.1.0 preview
Lowercase branding, new stone icon, floating dock, app notification settings, Quick Settings session clearing, UPI and email actions. Fixed duplicate lock and stale-result navigation paths.

# 1.0.0 preview
Initial Android release with native authentication, offline app selection, encrypted configuration, optional PIN, short-lived per-app grants, diagnostics and local history. See docs/VERIFICATION.md for test coverage.
