# Local privacy

rock queries launchable apps for names, icons, IDs and installation and update times and system-app status. A private package-removal receiver drops confirmed uninstallations from all three profiles. A disabled or temporarily invisible app can retain its rules. The accessibility service compares window package names to selected rules and ignores the active keyboard and certain transient system windows. It does not traverse views, read messages, input, clipboard or passwords, or request screen capture. Android verifies device credentials and biometrics. rock gets an outcome, never a fingerprint.

Profile rules, theme, a salted PIN verifier, retry state and optional events use an AES-GCM encrypted file in noBackupFilesDir with an Android Keystore key. Activity history defaults off. When enabled, it includes time, action and sometimes package ID. At most 150 entries are kept. Retention options are 1, 7 or 30 days. Expired items are filtered and pruned on startup and subsequent logging. Clear history or turn it off to erase entries. Grants remain in memory. Search, filters, selection, scroll position and an unfinished tip can remain in activity memory through a temporary switch. Closing the task clears that UI state. Android stores the enabled launcher alias. The initial intro version and update preferences are separate from the encrypted vault.

There is no analytics, advertising or account. App ordering uses package and label hints, configured rules and optional local history. Ranking is heuristic and never sends names or activity to GitHub. Links open externally in your browser. Revoke monitoring using Android Settings → Accessibility → rock. Uninstalling or clearing storage removes configuration and local protection.

## Optional external actions
Settings can hand the recipient address, display name, amount and note to a UPI app after review. The QR encodes the public recipient, currency and note without an amount. Scanning it shares those fields with your scanner. After a direct UPI handoff, rock checks the return code and a bounded status field in memory to report cancellation, reported failure or an unverified result. No response is logged or saved. It cannot confirm settlement. Your financial provider handles authorization. Copying the address writes it to the clipboard only when tapped. Share opens Android’s chooser with the public project link. No message is sent until you choose a destination and send it. The email action opens a draft in your chosen email app. External services apply their own privacy policies.


## GitHub updates

After verification and the first-run intro, rock checks the public release list on GitHub once per day when opened. Turn this off under Settings → Updates. Manual checks, APK downloads and release links contact GitHub and its file servers, which see ordinary HTTPS metadata such as your IP address. No credentials, identifiers, rules, package list or history are sent. Public release metadata, update preferences and the introduction version are saved in private preferences. Downloaded builds are kept in private cache. Only the chosen update file is shared with Android’s installer using a temporary read grant. You authorize installation in Android.

## Optional location

With precise background permission, ROCK can use Android proximity alerts and passive fixes for Home and Hostel. Setting a place requests one GPS fix. Only the configured centers are stored in the encrypted local vault. Observed fixes are discarded after evaluation, with no location history, coordinates in logs or location transmission by ROCK. Remove a center under Authentication or revoke location in Android Settings. See [setup and limitations](docs/ROCK-1.4.md).
