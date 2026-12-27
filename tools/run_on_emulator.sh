#!/bin/bash
# Installs the game on an Android emulator, lets it drive itself through every region, and keeps the log and pictures.
# run_on_emulator.sh API GPU   (GPU: swiftshader_indirect, or host for Mesa on a virtual display)
API=$1; GPU=${2:-swiftshader_indirect}; S=$ANDROID_HOME/cmdline-tools/latest/bin; export PATH=$S:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH
export ANDROID_AVD_HOME=$(mktemp -d); mkdir -p result; IMG="system-images;android-$API;google_apis;x86_64"; T0=$SECONDS
sdkmanager --install "$IMG" emulator platform-tools < /dev/null > result/sdk.txt 2>&1 || { tail -5 result/sdk.txt; exit 1; }
echo no | avdmanager create avd -n t -k "$IMG" -d pixel_2 > result/avd.txt 2>&1 || { cat result/avd.txt; exit 1; }
if [ $GPU = host ]; then Xvfb :7 -screen 0 1280x800x24 > /dev/null 2>&1 & export DISPLAY=:7; sleep 2; fi
emulator -avd t -no-window -no-audio -no-boot-anim -no-snapshot -gpu $GPU -memory 3072 -cores 3 > result/emulator.txt 2>&1 & EMU=$!
died() { echo "the emulator itself stopped after $((SECONDS - T0)) s"; tail -25 result/emulator.txt | cut -c1-300; sudo dmesg 2>/dev/null | grep -iE "killed process|out of memory|segfault" | tail -5; }
sleep 8; kill -0 $EMU 2>/dev/null || { died; exit 1; }
timeout 420 adb wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done' || { echo "no boot"; tail -20 result/emulator.txt; exit 1; }
adb shell wm size 400x720; adb shell wm density 160; adb shell settings put global window_animation_scale 0; adb logcat -G 8M; adb logcat -c
adb install -r dist/*.apk || exit 1
adb shell am start -W -n com.jainz.offroad/.StartActivity --es demo 1
ok=1; P=; for i in $(seq 1 90); do sleep 7; kill -0 $EMU 2>/dev/null || { died; break; }
  timeout 20 adb logcat -d -s offroad:* > result/now.txt || { echo "no answer from Android"; kill -0 $EMU 2>/dev/null || died; continue; }
  L=$(tail -1 result/now.txt); [ "$L" != "$P" ] && echo "$((SECONDS - T0))s $L"; P=$L
  if [ $((i % 4)) = 3 ]; then timeout 20 adb exec-out screencap > result/now.raw; python3 tools/look.py result/now.raw > result/l.txt 2>&1; tee -a result/look.txt < result/l.txt | head -1; timeout 20 adb exec-out screencap -p > result/shot-$(printf %03d $i).png; fi
  if grep -q "DEMO DONE" result/now.txt; then ok=0; break; fi
  case $i in 4) adb shell wm size 360x640;; 8) adb shell wm size 480x640; adb shell wm density 200;; 12) adb shell wm size 400x720; adb shell wm density 160;; esac # another screen: 16:9, 4:3 with other density, and back
  if grep -q "CRASH" result/now.txt; then break; fi; if [ $i -gt 4 ] && [ -z "$(timeout 20 adb shell pidof com.jainz.offroad)" ]; then echo "the game is gone"; break; fi; done
if kill -0 $EMU 2>/dev/null; then [ $ok = 1 ] && { timeout 20 adb shell run-as com.jainz.offroad true; timeout 20 adb shell dumpsys activity exit-info com.jainz.offroad | head -30; }; timeout 60 adb logcat -d > result/logcat.txt; timeout 20 adb shell dumpsys meminfo com.jainz.offroad | grep -E "TOTAL|Graphics|Native Heap|Java Heap" | head -8 | tee result/mem.txt; fi
grep -E "offroad *:|AndroidRuntime|DEBUG  *:" result/logcat.txt result/now.txt 2>/dev/null | cut -d: -f2- | sort -u | tail -120 > result/summary.txt
rm -f result/now.raw; [ "$(grep -c 'colours.*ok$' result/look.txt)" -ge 2 ] || { echo "no real picture seen"; ok=1; }
grep -q "GL ERROR\|gl error [1-9]" result/summary.txt && ok=1; grep "left out\|GL ERROR" result/summary.txt
[ $ok = 0 ] && echo "PASSED on Android $API, $GPU" | tee -a result/summary.txt || echo "FAILED on Android $API, $GPU" | tee -a result/summary.txt; kill $EMU 2>/dev/null; exit $ok
