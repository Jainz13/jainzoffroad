#!/bin/bash
# Installs the Blood version on an Android emulator, which translates the phone's machine code, and lets it play its own demo (garage, workshop, jobs, map, driving, far places, every
# picture setting) while the screen changes shape and the game loses the screen once. Fails on an error of the game or the graphics, when it is gone, or when "DEMO DONE" does not come within 12 minutes.
# emulator.sh API FOLDER_WITH_APK
API=$1; S=$ANDROID_HOME/cmdline-tools/latest/bin; export PATH=$S:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH
export ANDROID_AVD_HOME=$(mktemp -d); mkdir -p result; IMG="system-images;android-$API;google_apis;x86_64"; T0=$SECONDS; APP=com.jainz.blood
sdkmanager --install "$IMG" emulator platform-tools < /dev/null > result/sdk.txt 2>&1 || { tail -5 result/sdk.txt; exit 1; }
echo no | avdmanager create avd -n t -k "$IMG" -d pixel_2 > result/avd.txt 2>&1 || { cat result/avd.txt; exit 1; }
Xvfb :7 -screen 0 1280x800x24 > /dev/null 2>&1 & export DISPLAY=:7; sleep 2
adb start-server > /dev/null 2>&1; emulator -avd t -no-window -no-audio -no-boot-anim -no-snapshot -gpu host -memory 3072 -cores 3 > result/emulator.txt 2>&1 & EMU=$!
died() { echo "the emulator itself stopped after $((SECONDS - T0)) s"; tail -25 result/emulator.txt | cut -c1-300; sudo dmesg 2>/dev/null | grep -iE "killed process|out of memory|segfault" | tail -5; }
sleep 8; kill -0 $EMU 2>/dev/null || { died; exit 1; }
timeout 420 adb wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done' || { echo "no boot"; tail -20 result/emulator.txt; exit 1; }
echo "machine code it can run: $(adb shell getprop ro.product.cpu.abilist)"; adb shell wm size 400x720; adb shell wm density 160; adb shell settings put global window_animation_scale 0; adb logcat -G 8M; adb logcat -c
ls "$2"/*.apk > /dev/null || { echo "no app in $2"; exit 1; }
adb install -r "$2"/*.apk || exit 1
rm -f result/look.txt; adb shell am start -W -n $APP/.StartActivity --es demo 1
gone() { [ -z "$(timeout 20 adb shell pidof $APP | tr -d '\r')" ]; }
# what the game says of itself that ends the test: an error of the shell (CRASH), of the game (STOP, a trap) or of the graphics
BAD='CRASH|STOP|TRAP|trap:|error 0x0*[1-9a-f]|error [1-9]|shader .* (failed|refused)'
ok=1; why="no end after ${LIMIT:=720} s"; P=; START=$SECONDS; i=0; home=0
while [ $((SECONDS - START)) -lt $LIMIT ]; do sleep 6; i=$((i + 1)); kill -0 $EMU 2>/dev/null || { died; why="the emulator stopped"; break; }
  timeout 20 adb logcat -d -s blood:* > result/now.txt || { echo "no answer from Android"; continue; }
  L=$(grep -E "DEMO|READY|frames" result/now.txt | tail -1 | cut -c32-200); [ "$L" != "$P" ] && echo "$((SECONDS - T0))s $L"; P=$L
  if grep -qE "$BAD" result/now.txt; then why="the game reports an error"; grep -E "$BAD" result/now.txt | head -12 | cut -c1-400; break; fi
  if grep -q "DEMO DONE" result/now.txt; then ok=0; break; fi
  if [ $i -gt 4 ] && gone; then why="the game is gone"; echo "$why"; break; fi
  if [ $((i % 4)) = 3 ]; then timeout 20 adb exec-out screencap > result/now.raw; python3 tools/look.py result/now.raw > result/l.txt 2>&1; tee -a result/look.txt < result/l.txt | head -1; timeout 20 adb exec-out screencap -p > result/shot-$(printf %03d $i).png; fi
  case $i in 5) adb shell wm size 360x640;; 10) adb shell wm size 480x640; adb shell wm density 200;; 15) adb shell wm size 400x720; adb shell wm density 160;; esac # another screen: 16:9, 4:3 with other density, and back
  # fingers while it plays: the middle of the picture, where no button is, so that the demo is not led astray
  if [ $i = 8 ] || [ $i = 18 ]; then for k in 1 2 3; do timeout 20 adb shell input tap $((300 + k * 20)) 150; done; fi
  # once home and back, after the game was up: it has to go on where it was
  if [ $i -ge 20 ] && [ $home = 0 ] && grep -q "READY" result/now.txt; then home=1; B=$(grep -c "frames [1-9]" result/now.txt); timeout 20 adb shell input keyevent KEYCODE_HOME; sleep 5; gone && { why="gone when it lost the screen"; break; }
    timeout 30 adb shell am start -W -n $APP/.StartActivity --es demo 1; sleep 10; timeout 20 adb logcat -d -s blood:* > result/now.txt; A=$(grep -c "frames [1-9]" result/now.txt); echo "home and back: $B pictures' lines before, $A after"
    [ $A -gt $B ] || { why="it does not draw after coming back"; break; }; fi; done
if kill -0 $EMU 2>/dev/null; then
  if [ $ok = 0 ] && [ $home = 0 ]; then echo "the demo was over before home and back: doing it now"; B=$(grep -c "frames [1-9]" result/now.txt); timeout 20 adb shell input keyevent KEYCODE_HOME; sleep 5; timeout 30 adb shell am start -W -n $APP/.StartActivity; sleep 10
    timeout 20 adb logcat -d -s blood:* > result/now.txt; [ "$(grep -c "frames [1-9]" result/now.txt)" -gt $B ] && ! grep -qE "$BAD" result/now.txt || { ok=1; why="it does not go on after coming back"; }; fi
  [ $ok = 1 ] && timeout 20 adb shell dumpsys activity exit-info $APP | head -30; fi
[ "$(grep -c 'colours.*ok$' result/look.txt 2>/dev/null)" -ge 2 ] || { echo "no real picture seen"; [ $ok = 0 ] && why="no real picture seen"; ok=1; }
timeout 60 adb logcat -d > result/logcat.txt; timeout 20 adb shell dumpsys meminfo $APP | grep -E "TOTAL|Graphics|Native Heap" | head -5
grep "left out\|sound off" result/now.txt; grep -E "blood *:|AndroidRuntime|DEBUG  *:|linker|nativeloader" result/logcat.txt | grep -i "blood\|offroad\|DEBUG\|FATAL" | cut -c32-260 | uniq | tail -80 > result/summary.txt; rm -f result/now.raw
[ $ok = 0 ] && echo "PASSED on Android $API, $2" | tee -a result/summary.txt || echo "FAILED on Android $API, $2: $why" | tee -a result/summary.txt; kill $EMU 2>/dev/null; exit $ok
