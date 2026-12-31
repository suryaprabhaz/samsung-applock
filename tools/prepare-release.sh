#!/usr/bin/env bash
# Run after signing on a trusted host. Upload only a verified public APK.
set -euo pipefail
version=${1:?Supply the version without v}
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
apk="build/dist/rock-v$version-release.apk"
repo=suryaprabhaz/samsung-applock
git diff --quiet HEAD -- app gradle gradlew gradlew.bat '*.gradle.kts' gradle.properties
(cd build/dist && sha256sum -c SHA256SUMS.txt)
cert=$(apksigner verify --print-certs "$apk" | awk '/certificate SHA-256 digest:/ {print $NF}')
test "$cert" = fcc802998925a0aa0e894d82aad8702241a8088d72abf8c09332353ab9f1b61f
info=$(aapt dump badging "$apk")
code=$(sed -n "s/^package: .*versionCode='\\([0-9]*\\)'.*/\\1/p" <<< "$info")
[[ "$code" =~ ^[1-9][0-9]*$ && "$info" != *application-debuggable* ]]
grep -F "package: name='com.rizz.rock' versionCode='$code' versionName='$version'" <<< "$info"
zipalign -c -P 16 4 "$apk"
blob=$(git hash-object "$apk")
if [[ "${2:-}" != "--already-uploaded" ]]; then
  uploaded=$(base64 < "$apk" | jq -Rs '{encoding:"base64",content:gsub("\\s";"")}' | gh api "repos/$repo/git/blobs" --input - --jq .sha)
  test "$uploaded" = "$blob"
fi
mkdir -p release
jq -n --arg source "$(git rev-parse HEAD)" --arg version "$version" --argjson code "$code" --arg blob "$blob" \
  --arg sha256 "$(sha256sum "$apk" | cut -d' ' -f1)" '{source:$source,version:$version,code:$code,blob:$blob,sha256:$sha256}' > release/verified.json
