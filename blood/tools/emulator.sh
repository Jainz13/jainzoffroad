#!/bin/bash
# Installs the Blood version on an Android emulator, which translates the phone's machine code, and checks that it loads, draws and plays itself through the whole game (game/demo.blood) to its end.
# emulator.sh API FOLDER_WITH_APK
API=$1; S=$ANDROID_HOME/cmdline-tools/latest/bin; export PATH=$S:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH
export ANDROID_AVD_HOME=$(mktemp -d); mkdir -p result; IMG="system-images;android-$API;google_apis;x86_64"; T0=$SECONDS; APP=com.jainz.blood
sdkmanager --install "$IMG" emulator platform-tools < /dev/null > result/sdk.txt 2>&1 || { tail -5 result/sdk.txt; exit 1; }
echo no | avdmanager create avd -n t -k "$IMG" -d pixel_2 > result/avd.txt 2>&1 || { cat result/avd.txt; exit 1; }
Xvfb :7 -screen 0 1280x800x24 > /dev/null 2>&1 & export DISPLAY=:7; sleep 2
emulator -avd t -no-window -no-audio -no-boot-anim -no-snapshot -gpu host -memory 3072 -cores 3 > result/emulator.txt 2>&1 & EMU=$!
timeout 420 adb wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done' || { echo "no boot"; tail -20 result/emulator.txt; exit 1; }
echo "machine code it can run: $(adb shell getprop ro.product.cpu.abilist)"; adb shell wm size 400x720; adb shell wm density 160; adb logcat -G 8M; adb logcat -c
adb install -r "$2"/*.apk || exit 1
adb shell am start -W -n $APP/.Main --ez demo true; N=0; ok=1; SECS=${RUN_SECS:-420}
for i in $(seq 1 $((SECS / 5))); do sleep 5; timeout 20 adb logcat -d -s blood:* > result/now.txt; N=$(grep -c "frames [1-9]" result/now.txt); [ -z "$(timeout 20 adb shell pidof $APP)" ] && { echo "the game is gone"; N=0; break; }; grep -q "STOP\|stopped" result/now.txt && { N=0; break; }
  if [ $((i % 3)) = 0 ]; then timeout 20 adb exec-out screencap > result/now.raw; python3 tools/look.py result/now.raw 2>&1 | tee -a result/look.txt; timeout 20 adb exec-out screencap -p > result/shot-$i.png; fi
  grep -q "DEMO DONE" result/now.txt && [ $i -ge 12 ] && break; done
[ $N -ge 8 ] && [ "$(grep -c 'colours.*ok$' result/look.txt)" -ge 2 ] && ! grep -q "graphics error [1-9]" result/now.txt && grep -q "DEMO DONE" result/now.txt && ok=0
timeout 60 adb logcat -d > result/logcat.txt; grep -h -o "DEMO.*" result/now.txt; timeout 20 adb shell dumpsys meminfo $APP | grep -E "TOTAL|Graphics|Native Heap" | head -5
grep -E "blood *:|AndroidRuntime|DEBUG  *:|linker|nativeloader" result/logcat.txt | grep -i "blood\|offroad\|DEBUG\|FATAL" | cut -c32-260 | uniq | tail -80 > result/summary.txt; rm -f result/now.raw
[ $ok = 0 ] && echo "PASSED on Android $API, $2" | tee -a result/summary.txt || echo "FAILED on Android $API, $2" | tee -a result/summary.txt; kill $EMU 2>/dev/null; exit $ok
