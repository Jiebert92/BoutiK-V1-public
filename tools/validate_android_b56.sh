#!/bin/sh
# Build/lint/unit tests are separate from device acceptance. No production data is changed.
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
mkdir -p "$ROOT/evidence/AUDIT-B56/local-android"
cd "$ROOT/android-client"
sh ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug > "$ROOT/evidence/AUDIT-B56/local-android/build.log" 2>&1 || {
  cat "$ROOT/evidence/AUDIT-B56/local-android/build.log"
  printf '%s\n' 'ANDROID_BUILD_FAILED_OR_BLOCKED. No release certification.'
  exit 1
}
printf '%s\n' 'BUILD_LINT_UNIT_PASS. Device acceptance still required.'
if [ "${RUN_DEVICE_TESTS:-0}" = 1 ]; then
  sh ./gradlew :app:connectedDebugAndroidTest > "$ROOT/evidence/AUDIT-B56/local-android/instrumentation.log" 2>&1 || {
    cat "$ROOT/evidence/AUDIT-B56/local-android/instrumentation.log"
    printf '%s\n' 'DEVICE_TESTS_FAILED_OR_BLOCKED. No release certification.'
    exit 2
  }
  printf '%s\n' 'INSTRUMENTATION_PASS. Complete manual acceptance matrix before deployment.'
else
  printf '%s\n' 'DEVICE_TESTS_NOT_RUN. Set RUN_DEVICE_TESTS=1 with a test device/emulator to run them.'
fi
