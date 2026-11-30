#!/usr/bin/env bash
set -uo pipefail
mkdir -p visual-evidence
gradle --no-daemon connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.mersel.mannequin.RenderEvidenceTest
status=$?
adb logcat -d > visual-evidence/logcat.txt || true
adb pull /sdcard/Android/data/com.mersel.mannequin/files/visual-evidence/. visual-evidence/ || true
if [ "$status" -ne 0 ]; then exit "$status"; fi
count=$(find visual-evidence -name '*-viewport.png' | wc -l)
if [ "$count" -ne 34 ]; then
  echo "Expected 34 viewport captures; got $count"
  exit 1
fi
