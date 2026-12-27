#!/bin/bash
# Installs the game on an Android emulator, lets it drive itself through every region, and keeps the log and pictures.
API=$1; S=$ANDROID_HOME/cmdline-tools/latest/bin; export PATH=$S:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH
export ANDROID_AVD_HOME=$(mktemp -d); mkdir -p result; IMG="system-images;android-$API;google_apis;x86_64"
sdkmanager --install "$IMG" emulator platform-tools < /dev/null > result/sdk.txt 2>&1 || { tail -5 result/sdk.txt; exit 1; }
echo no | avdmanager create avd -n t -k "$IMG" -d pixel_2 > result/avd.txt 2>&1 || { cat result/avd.txt; exit 1; }
emulator -avd t -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -memory 4096 -cores 4 > result/emulator.txt 2>&1 &
sleep 8; kill -0 $! 2>/dev/null || { echo "the emulator stopped"; tail -20 result/emulator.txt; exit 1; }
timeout 420 adb wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done' || { echo "no boot"; tail -20 result/emulator.txt; exit 1; }
adb shell wm size 540x960; adb shell wm density 200; adb shell settings put global window_animation_scale 0; adb logcat -G 8M; adb logcat -c
adb install -r dist/*.apk || exit 1
adb shell am start -W -n com.jainz.offroad/.StartActivity --es demo 1
ok=1; for i in $(seq 1 100); do sleep 10; L=$(adb logcat -d -s offroad:* | tail -1); echo "$i $L"; [ $((i % 4)) = 1 ] && adb exec-out screencap -p > result/shot-$(printf %03d $i).png
  if [ $((i % 5)) = 4 ]; then adb exec-out screencap > result/now.raw; python3 tools/look.py result/now.raw | tee -a result/look.txt; fi
  if adb logcat -d -s offroad:* | grep -q "DEMO DONE"; then ok=0; break; fi
  if adb logcat -d -s offroad:* | grep -q "CRASH"; then break; fi; if [ $i -gt 3 ] && [ -z "$(adb shell pidof com.jainz.offroad)" ]; then echo "the game is gone"; break; fi; done
adb exec-out screencap -p > result/last.png; adb logcat -d > result/logcat.txt; adb logcat -d -s offroad:* AndroidRuntime:E DEBUG:F libc:F > result/summary.txt; adb shell dumpsys activity exit-info com.jainz.offroad >> result/summary.txt 2>/dev/null
rm -f result/now.raw; [ "$(grep -c 'colours.*ok$' result/look.txt)" -ge 2 ] || { echo "no real picture seen"; ok=1; }
grep -q "GL ERROR\|gl error [1-9]" result/summary.txt && ok=1; grep "left out" result/summary.txt
[ $ok = 0 ] && echo "PASSED on Android $API" | tee -a result/summary.txt || echo "FAILED on Android $API" | tee -a result/summary.txt; exit $ok
