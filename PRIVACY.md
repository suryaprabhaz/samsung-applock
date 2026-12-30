# Local privacy

rock queries launchable apps for names, icons, IDs and installation times. The accessibility service compares window package names to selected rules and ignores the active keyboard and certain transient system windows. It does not traverse views, read messages, input, clipboard or passwords, or request screen capture. Android verifies device credentials and biometrics. rock gets an outcome, never a fingerprint.

Rules, appearance, a salted PIN verifier, retry state and optional events use an AES-GCM encrypted file in noBackupFilesDir with an Android Keystore key. Activity history defaults off. When enabled, it includes time, action and sometimes package ID. At most 150 entries are kept. Retention options are 1, 7 or 30 days. Expired items are filtered and pruned on startup and subsequent logging. Clear history or turn it off to erase entries. Grants remain in memory.

There is no internet permission, analytics, advertising or account. Links open externally in your browser. Revoke monitoring using Android Settings → Accessibility → rock. Uninstalling or clearing storage removes configuration and local protection.

## Optional external actions
Settings can hand the recipient address, display name, amount and note to a UPI app after review. No bank details, payment authorization or status are processed by rock. Copying the address writes it to the clipboard only when tapped. The email action opens a draft in your chosen email app. External services apply their own privacy policies.
