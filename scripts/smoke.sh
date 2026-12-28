#!/usr/bin/env bash
# Installs the APK on the CI emulator, launches it and checks that real channels load.
adb install -r app/build/outputs/apk/debug/app-debug.apk || exit 1
adb logcat -c
adb shell am start -W -n com.hichamkm.hichamtv/.MainActivity
for i in $(seq 1 36); do
  sleep 5
  adb logcat -d | grep -qE "HICHAMTV.*loaded [1-9][0-9]+ channels" && break
done
adb logcat -d > logcat.txt
echo "::notice title=emulator::$(grep -oE 'loaded [0-9]+ channels' logcat.txt | tail -1) | pid=$(adb shell pidof com.hichamkm.hichamtv)"
if grep -A8 "FATAL EXCEPTION" logcat.txt; then
  echo "::error title=crash::$(grep -A6 'FATAL EXCEPTION' logcat.txt | cut -c32- | tr '\n' ' ' | cut -c1-900)"; exit 1
fi
grep -qE "loaded [1-9][0-9]+ channels" logcat.txt
