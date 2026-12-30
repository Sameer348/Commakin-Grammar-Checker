#!/bin/bash
# Runs on a booted emulator: UI tests against the debug build, then a smoke test of the real release build.
set -uo pipefail
id=com.commakin.grammarchecker.spellcheck
mkdir -p shots
apk() { find apks -name "$1" | head -1; }
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell mkdir -p /data/local/tmp/shots
# A freshly booted emulator can show "Pixel Launcher isn't responding" over the test; our own hangs are looked for below.
adb shell settings put global hide_error_dialogs 1
adb install -r "$(apk app-debug.apk)" && adb install -r "$(apk app-debug-androidTest.apk)" || exit 1
adb logcat -c
adb shell am instrument -w -e numShards 2 -e shardIndex ${1:-0} $id.test/androidx.test.runner.AndroidJUnitRunner | tee shots/result.txt
adb pull /data/local/tmp/shots/. shots/ >/dev/null
adb logcat -d -s AndroidRuntime:E Commakin:V TestRunner:I > shots/log.txt
adb uninstall $id.test >/dev/null; adb uninstall $id >/dev/null
fail=0
grep -q "^OK (" shots/result.txt || fail=1
adb logcat -d -b all | grep "ANR in $id" && { echo "COMMAKIN STOPPED RESPONDING"; fail=1; }

# The release build is minified, so prove the engine still answers there.
adb install "$(apk app-release.apk)" || exit 1
adb shell "am start -W -n $id/.CheckActivity -a android.intent.action.PROCESS_TEXT -t text/plain --es android.intent.extra.PROCESS_TEXT 'This is an test.'"
sleep 6
adb shell uiautomator dump /data/local/tmp/ui.xml >/dev/null; adb pull /data/local/tmp/ui.xml shots/release.xml >/dev/null
adb exec-out screencap -p > shots/release.png
grep -q "1 thing to look at" shots/release.xml && echo "Release build checks text" || { echo "RELEASE BUILD FAILED"; adb logcat -d | grep -E "AndroidRuntime|commakin" | tail -40; fail=1; }
exit $fail
