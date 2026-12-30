# Signing and distribution

Local assembleRelease produces an optimized unsigned APK. Keep a permanent Android signing key offline with protected backups. To deploy with the tag workflow, configure repository Actions secrets ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS and ANDROID_KEY_PASSWORD. Only trusted maintainers should be able to push release tags. The workflow signs with apksigner and verifies before upload. With no keystore it selects the debug build and labels the preview accordingly. A new CI machine may use a new certificate.

The initial preview is locally R8-optimized and signed with the Android debug keystore. It is non-debuggable but carries a debug signature. Android requires matching certificates for in-place upgrades. Uninstalling erases the configuration.

Before pushing a vX.Y.Z tag inspect remote tags and releases, update the app version and release notes and check the exact commit. Existing releases are preserved. For manual publication verify with apksigner verify --verbose --print-certs, zipalign -c -P 16 4, aapt dump badging and SHA-256. Download the published file and compare the hash.
