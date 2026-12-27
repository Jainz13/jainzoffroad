#!/bin/bash
# Builds the signed APK with Ubuntu's Android tools.
# Needs: openjdk-21, aapt, dalvik-exchange, zipalign, apksigner, android-sdk-platform-23,
# libraries come from Maven Central through get_libs.sh
set -e
cd "$(dirname "$0")"; ./get_libs.sh
unset JAVA_TOOL_OPTIONS
PLAT=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
CJAR=${COMPILE_JAR:-lib/android/android-all-14.jar}
ASM="--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED"
OUT=$(mktemp -d /tmp/offroad-apk-XXXXXX); mkdir -p "$OUT/cls" "$OUT/apk/lib" "$OUT/t"
aapt package -f -m -M android/AndroidManifest.xml -S android/res -I "$CJAR" -F "$OUT/base.apk" 2>&1 | grep -v -E "WARN|warning" || true
javac -nowarn -source 8 -target 8 -bootclasspath "$CJAR:$PLAT" -cp lib/desktop/gdx-1.14.2.jar:lib/desktop/gdx-jnigen-loader-2.5.2.jar:lib/android/gdx-backend-android.jar -d "$OUT/cls" $(find src android/src -name '*.java') > "$OUT/javac.txt" 2>&1 || { grep -A3 "error:" "$OUT/javac.txt"; echo "STOP: the code does not compile"; exit 1; }
# the libraries are turned into Android code once and kept in lib/android
LIBS=lib/android/libs-dex-2.jar
if [ ! -f "$LIBS" ]; then
  mkdir -p "$OUT/l"
  for j in lib/desktop/gdx-1.14.2.jar lib/desktop/gdx-jnigen-loader-2.5.2.jar lib/android/gdx-backend-android.jar; do unzip -q -o "$j" '*.class' -d "$OUT/l"; done
  (cd "$OUT/l" && zip -q -r ../libs.jar . -x 'META-INF/*' 'com/badlogic/gdx/backends/android/AndroidFragmentApplication*' 'com/badlogic/gdx/backends/android/keyboardheight/AndroidX*' 'com/badlogic/gdx/backends/android/keyboardheight/Standard*')
  # Android can't run Java lambdas as they are, and dx leaves them in: turn them into ordinary classes first
  java $ASM tools/Desugar.java "$OUT/libs.jar" "$OUT/libs2.jar"
  /usr/bin/dalvik-exchange --dex --min-sdk-version=26 --output="$LIBS" "$OUT/libs2.jar"
fi
(cd "$OUT/cls" && zip -q -r ../app.jar .)
java $ASM tools/Desugar.java "$OUT/app.jar" "$OUT/app2.jar"
/usr/bin/dalvik-exchange --dex --min-sdk-version=26 --output="$OUT/app-dex.jar" "$OUT/app2.jar"
cp "$OUT/base.apk" "$OUT/u.apk"
for d in "$OUT/app-dex.jar" "$LIBS"; do mkdir -p "$OUT/c"; unzip -q -o "$d" classes.dex -d "$OUT/c"; if dexdump -d "$OUT/c/classes.dex" 2>/dev/null | grep -q invoke-custom; then echo "STOP: $d still holds code Android can't run"; exit 1; fi; done
unzip -q -o "$OUT/app-dex.jar" classes.dex -d "$OUT/apk"
unzip -q -o "$LIBS" classes.dex -d "$OUT/t"; mv "$OUT/t/classes.dex" "$OUT/apk/classes2.dex"
for abi in arm64-v8a armeabi-v7a x86_64; do mkdir -p "$OUT/apk/lib/$abi"; unzip -q -o "lib/android/gdx-platform-1.14.2-natives-$abi.jar" '*.so' -d "$OUT/apk/lib/$abi"; done
cp -r assets "$OUT/apk/assets"
(cd "$OUT/apk" && zip -q -r ../u.apk .)
zipalign -p 4 "$OUT/u.apk" "$OUT/a.apk"
# signing/ is private and not in the repository. Without it a new key is made, and such an app can't update an installed one.
mkdir -p signing; [ -f signing/pass.txt ] || head -c 18 /dev/urandom | base64 | tr -d '/+=\n' > signing/pass.txt; PASS=$(cat signing/pass.txt)
[ -f signing/offroad.keystore ] || { keytool -genkeypair -keystore signing/offroad.keystore -storepass "$PASS" -keypass "$PASS" -alias offroad -keyalg RSA -keysize 2048 -validity 12000 -dname "CN=Jainz Offroad"; }
V=$(grep -o 'versionName="[^"]*"' android/AndroidManifest.xml | cut -d'"' -f2)
mkdir -p dist
apksigner sign --v4-signing-enabled false --ks signing/offroad.keystore --ks-pass file:signing/pass.txt --min-sdk-version 26 --out "dist/JainzOffroad-$V.apk" "$OUT/a.apk"
apksigner verify --min-sdk-version 26 -v "dist/JainzOffroad-$V.apk" | head -4
ls -la dist
