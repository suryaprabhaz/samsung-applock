# Signing and distribution

Local assembleRelease produces an optimized unsigned APK. Keep a permanent Android signing key offline with protected backups. To deploy with the tag workflow, configure repository Actions secrets ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS and ANDROID_KEY_PASSWORD. Only trusted maintainers should be able to push release tags. The workflow signs with apksigner and verifies before upload. Without a keystore the workflow only uploads a test artifact to Actions. An ephemeral certificate cannot update installed builds. Manually publish the verified APK signed by the original key and its SHA256SUMS.txt, or configure a persistent signing identity before publication.

The initial preview is locally R8-optimized and signed with the Android debug keystore. It is non-debuggable but carries a debug signature. Android requires matching certificates for in-place upgrades. Uninstalling erases the configuration.

Before pushing a vX.Y.Z tag inspect remote tags and releases, update the app version and release notes and check the exact commit. Existing releases are preserved. For manual publication verify with apksigner verify --verbose --print-certs, zipalign -c -P 16 4, aapt dump badging and SHA-256. Download the published file and compare the hash.


Release tags must use vMAJOR.MINOR.PATCH. Increment versionCode on each release. The client recognizes rock-vX.Y.Z-release.apk or rock-vX.Y.Z-debug.apk. Require GitHub’s SHA-256 asset digest, a matching version name, newer code, the com.rizz.rock package and the same signing certificates. Releases with differently signed APKs are incompatible.

## Restore the 1.3.0 update path

The published 1.4.1 preview has a temporary certificate. Reserve the original key for a new version with a higher version code. The 1.4.1 helper below is for local verification only. Do not replace the published assets.

Keep the installed app and its rules. Do not upload a keystore to the repository. Use the original build laptop with JDK 17 or newer and Android SDK build-tools. Unpack the 1.4.1 signing kit into a private folder. From that folder run the following command.

```
java SignRock.java
```

The helper checks the default Android development key at `~/.android/debug.keystore` against the verified 1.3.0 certificate before signing. An optional first argument selects another local copy of the same development keystore. The helper requires the standard Android debug alias and password. It checks the unsigned APK against `unsigned.sha256`, runs Android apksigner locally and writes the verified release APK and SHA256SUMS.txt. It does not publish anything.

For a source build, run `./gradlew assembleRelease`, copy the unsigned APK to `rock-v1.4.1-unsigned.apk` beside the helper and place the SHA-256 hex digest alone in `unsigned.sha256`. Review the code before signing. Keep a protected backup of the matching keystore. If the key is missing, recover it from the original machine or backups. A public certificate cannot sign an update.
