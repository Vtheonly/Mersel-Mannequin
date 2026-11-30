#!/usr/bin/env bash
set -uo pipefail
mkdir -p visual-evidence
# Use a modest phone-sized software-rendered display; do not bypass image assertions.
adb shell wm size 720x1600 || exit $?
adb shell wm density 320 || exit $?
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard || true
adb logcat -c || true
gradle --no-daemon assembleDebug assembleDebugAndroidTest || exit $?
adb install -r app/build/outputs/apk/debug/app-debug.apk || exit $?
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk || exit $?
adb shell am instrument -w -r -e class com.mersel.mannequin.RenderEvidenceTest com.mersel.mannequin.test/androidx.test.runner.AndroidJUnitRunner | tee visual-evidence/instrumentation.txt
status=${PIPESTATUS[0]}
adb logcat -d > visual-evidence/logcat.txt || true
adb exec-out run-as com.mersel.mannequin tar -C files/visual-evidence -cf - . > visual-evidence/screenshots.tar
tar -xf visual-evidence/screenshots.tar -C visual-evidence || true
if [ "$status" -ne 0 ] || grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|shortMsg=' visual-evidence/instrumentation.txt; then exit 1; fi
count=$(find visual-evidence -name '*-viewport.png' | wc -l)
# 99 original product states + one independent probe + three garment views.
if [ "$count" -ne 103 ]; then
  echo "Expected 103 viewport captures; got $count"
  exit 1
fi
