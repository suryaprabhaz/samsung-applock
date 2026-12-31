#!/usr/bin/env bash
# Disposable CI emulator only. Expects a test.notes policy from PersistenceTest.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == true ]]
[[ "$(adb get-serialno)" == emulator-* ]]
export PATH="$ANDROID_HOME/build-tools/37.0.0:$PATH"
cd "$RUNNER_TEMP"
cat > AndroidManifest.xml <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="test.notes">
  <uses-sdk android:minSdkVersion="29" android:targetSdkVersion="35"/>
  <application android:hasCode="false" android:label="ROCK test notes">
    <activity android:name="android.app.Activity" android:exported="true">
      <intent-filter>
        <action android:name="android.intent.action.MAIN"/>
        <category android:name="android.intent.category.LAUNCHER"/>
      </intent-filter>
    </activity>
  </application>
</manifest>
XML
sdk_jar=$(find "$ANDROID_HOME/platforms" -name android.jar | sort -V | tail -1)
aapt2 link -I "$sdk_jar" --manifest AndroidManifest.xml -o fixture.apk
keytool -genkeypair -keystore fixture.p12 -storepass android -alias fixture -keyalg RSA -keysize 2048 -validity 1 -dname "CN=Disposable Test"
apksigner sign --ks fixture.p12 --ks-pass pass:android fixture.apk
adb install fixture.apk
adb shell input keyevent HOME
adb shell settings put secure enabled_accessibility_services com.rizz.rock/.Monitor
adb shell settings put secure accessibility_enabled 1
trap 'adb shell settings delete secure enabled_accessibility_services; adb shell appops set com.rizz.rock GET_USAGE_STATS default; adb uninstall test.notes' EXIT
sleep 4
adb shell dumpsys accessibility | grep -i 'com.rizz.rock' | head -c 1200 || true
adb logcat -c
for launch in 1 2 3 4 5 6; do
  adb shell input keyevent HOME
  for attempt in {1..30}; do
    adb shell dumpsys activity activities | grep -E '(topResumedActivity|mResumedActivity|ResumedActivity)' > home.txt || true
    if grep -q 'com.android.launcher' home.txt; then break; fi
    sleep 0.25
  done
  grep 'com.android.launcher' home.txt
  sleep 1
  if (( launch % 2 )); then adb shell am force-stop test.notes; fi
  adb shell am start -n test.notes/android.app.Activity
  for attempt in {1..20}; do
    if adb shell dumpsys activity activities | grep -E '(topResumedActivity|mResumedActivity|ResumedActivity).*com.rizz.rock/.Gate' >/dev/null; then break; fi
    sleep 0.25
  done
  adb shell dumpsys activity activities | grep -E '(topResumedActivity|mResumedActivity|ResumedActivity)' | tee top.txt
  if ! grep -F 'com.rizz.rock/.Gate' top.txt; then
    adb logcat -d -s RockTiming:D ActivityTaskManager:W AndroidRuntime:E | tail -60
    exit 1
  fi
  # The task manager can report RESUMED before AndroidX submits the prompt.
  # Wait for each request, including the last one, before moving to Home.
  for attempt in {1..40}; do
    adb logcat -d -s RockTiming:D > samples.txt
    if [[ "$(grep -c 'detection to biometric request' samples.txt)" -ge "$launch" ]]; then break; fi
    sleep 0.25
  done
  grep 'detection to biometric request' samples.txt | tail -1
  test "$(grep -c 'detection to biometric request' samples.txt)" -eq "$launch"
  if [[ "$launch" = 1 ]]; then
    adb shell cmd statusbar expand-notifications
    sleep 1
    adb shell cmd statusbar expand-settings
    sleep 1
    adb shell cmd statusbar collapse
    sleep 1
  fi
done
adb logcat -d -s RockTiming:D | grep 'detection to biometric request' | tee timings.txt
test "$(wc -l < timings.txt)" -eq 6

# Normal launches above run with Usage Access off. Exercise the opt-in recovery path here.
adb shell appops set com.rizz.rock GET_USAGE_STATS allow
adb shell appops get com.rizz.rock GET_USAGE_STATS | grep -i allow
# Overlap launches without waiting for Home or a prompt between each switch.
# Assert the final foreground task for each burst, not a prompt count for
# intermediate activities that may never have become visible.
for burst in 1 2 3; do
  # Queue both transitions through ActivityManager so a delayed HOME key
  # cannot land after the final requested app. No sleeps or prompt waits.
  adb shell 'for step in 1 2 3 4; do am start -a android.intent.action.MAIN -c android.intent.category.HOME; am start -n test.notes/android.app.Activity; done'
  for attempt in {1..30}; do
    adb shell dumpsys activity activities | grep -E '(topResumedActivity|mResumedActivity|ResumedActivity)' > burst.txt || true
    if grep -Fq 'com.rizz.rock/.Gate' burst.txt; then break; fi
    sleep 0.2
  done
  if ! grep -F 'com.rizz.rock/.Gate' burst.txt; then
    cat burst.txt
    adb logcat -d -s RockTiming:D ActivityTaskManager:I AndroidRuntime:E | tail -55
    exit 1
  fi
  sleep 0.75
  adb shell dumpsys activity activities | grep -E '(topResumedActivity|mResumedActivity|ResumedActivity).*com.rizz.rock/.Gate'
done
