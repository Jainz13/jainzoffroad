#!/bin/bash
# Builds and signs the Blood version of the game. Use: build_apk.sh [LIBRARY.so]   (without one it is built here)
# Needs what ../build_android.sh needs, and Blood 0.0.28. The key is private and not in the repository; without it a new one is made.
set -e; LIB=${1:+$(realpath "$1")}; cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS
PLAT=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}; CJAR=${COMPILE_JAR:-../lib/android/android-all-14.jar}; [ -f "$CJAR" ] || { (cd .. && ./get_libs.sh); }; SIGN=${SIGNING:-../signing}
OUT=$(mktemp -d /tmp/blood-apk-XXXXXX); mkdir -p "$OUT/cls" "$OUT/apk/lib/arm64-v8a" "$OUT/apk/assets" dist
if [ -n "$LIB" ]; then cp "$LIB" "$OUT/apk/lib/arm64-v8a/liboffroad.so"; else ./build_lib.sh phone "$OUT/apk/lib/arm64-v8a/liboffroad.so"; fi
aapt package -f -m -M android/AndroidManifest.xml -S android/res -I "$CJAR" -F "$OUT/u.apk" 2>&1 | grep -v -E "WARN|warning" || true
javac -nowarn -source 8 -target 8 -bootclasspath "$CJAR:$PLAT" -d "$OUT/cls" $(find android/src -name '*.java') > "$OUT/javac.txt" 2>&1 || { grep -A3 "error:" "$OUT/javac.txt"; echo "STOP: the shell does not compile"; exit 1; }
/usr/bin/dalvik-exchange --dex --min-sdk-version=26 --output="$OUT/apk/classes.dex" "$OUT/cls"
if dexdump -d "$OUT/apk/classes.dex" 2>/dev/null | grep -q invoke-custom; then echo "STOP: the shell holds code Android can't run"; exit 1; fi
check/names.sh "$OUT/apk/classes.dex" "$OUT/apk/lib/arm64-v8a/liboffroad.so" || exit 1
(cd "$OUT/apk" && zip -q -r ../u.apk classes.dex lib)
# kept as it is, not squeezed: the game reads it straight out of the APK
python3 tools/pack.py ../assets "$OUT/apk/assets/data.pack"; (cd "$OUT/apk" && zip -q -0 ../u.apk assets/data.pack)
zipalign -p 4 "$OUT/u.apk" "$OUT/a.apk"
mkdir -p "$SIGN"; [ -f "$SIGN/pass.txt" ] || head -c 18 /dev/urandom | base64 | tr -d '/+=\n' > "$SIGN/pass.txt"
[ -f "$SIGN/offroad.keystore" ] || { P=$(cat "$SIGN/pass.txt"); keytool -genkeypair -keystore "$SIGN/offroad.keystore" -storepass "$P" -keypass "$P" -alias offroad -keyalg RSA -keysize 2048 -validity 12000 -dname "CN=Jainz Offroad"; }
V=$(grep -o 'versionName="[^"]*"' android/AndroidManifest.xml | cut -d'"' -f2)
apksigner sign --v4-signing-enabled false --ks "$SIGN/offroad.keystore" --ks-pass "file:$SIGN/pass.txt" --min-sdk-version 28 --out "dist/OffroadBlood-$V.apk" "$OUT/a.apk"
apksigner verify --min-sdk-version 28 -v "dist/OffroadBlood-$V.apk" | head -4; ls -la dist
