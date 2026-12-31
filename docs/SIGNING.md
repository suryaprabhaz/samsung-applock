# Signing ROCK from 1.4.2 onward

The signing certificate SHA-256 is `fcc802998925a0aa0e894d82aad8702241a8088d72abf8c09332353ab9f1b61f`. The private key lives in the owner's encrypted PKCS12 file under alias `rock`. Keep two private backups and store the password separately. Never put either file in Git, a build artifact, an issue or a release. The public certificate cannot recover the key.

ROCK 1.4.2 starts a new installation line. Android rejects updates across the different signing certificates of earlier previews. Preserve the application ID, signing key and vault alias. Increase both the numeric version code and semantic version for every future update. A future signing transition requires a separate migration review.

## Offline signing

1. Review the exact commit and version. Build with JDK 17 or newer, the required SDK and `./gradlew testDebugUnitTest lintDebug assembleRelease`.
2. Run the following from the repository root, substituting the protected paths and actual version. Use a password file readable only by its owner. The helper checks the key before signing and refuses to overwrite an existing APK.

```sh
java tools/SignRock.java /private/ROCK-release.p12 /private/password.txt 1.4.2
cd build/dist
sha256sum -c SHA256SUMS.txt
apksigner verify --verbose --print-certs rock-v1.4.2-release.apk
aapt dump badging rock-v1.4.2-release.apk
zipalign -c -P 16 4 rock-v1.4.2-release.apk
```

3. Check version, code, package, signing certificate, upgrade behavior and test results. Publish only the signed APK and SHA256SUMS.txt under the matching tag. Download again and recheck both signature and digest. Never replace an existing release.

## Optional GitHub signing

The release workflow checks the pinned certificate and stops without a configured key. To use a trusted, protected Actions environment, configure ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS and ANDROID_KEY_PASSWORD in repository secrets. Use alias `rock` and the same password for the store and key. Limit tag creation and review workflow changes before exposing signing credentials. No GitHub signing secrets were configured for 1.4.2.

## Repeatable offline publication

Use this path for an offline key. No signing credentials are needed in GitHub.

1. Push the versioned app changes to main. Wait for both Android build and Android compatibility to pass on that exact commit. Build and sign from that clean revision as described above.
2. Update docs/RELEASE.md with a heading matching the version, for example `## ROCK 1.4.4`. From the tested revision, run `bash tools/prepare-release.sh 1.4.4` with gh, jq and SDK build tools on PATH. The script uploads only the verified public APK as a Git blob. If a trusted GitHub connector has already uploaded the byte-identical blob, pass `--already-uploaded`.
3. Inspect release/verified.json and the release notes. Commit and push them together as one direct child of the tested commit. Do not change application or Gradle files in the publication commit. The manifest triggers the release. A signing file, password, unsigned package or debug APK must never be committed.
4. The publication job checks both successful runs, package, version, increasing code, pinned certificate, digest, alignment and archive. It creates a new release. Verify the public download using SHA256SUMS.txt and apksigner. Preserve existing releases.

Git blobs outside a tree may be garbage collected. Publish promptly and retain your own signed APK. The manifest links the artifact to the tested source by operator attestation. It does not prove a reproducible build.
