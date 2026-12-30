#!/bin/bash
# The same three drives in Java and in Blood: how far apart they end up, and what one step of the physics costs.
# Use: run.sh [OUT_FOLDER]. Needs a JDK, Blood, and the Java version's libraries in lib/desktop (LIBS=folder for elsewhere).
set -e; cd "$(dirname "$0")"; B=$PWD; R=$(realpath ../..); O=$(realpath -m "${1:-/tmp/blood-bench}"); L=${LIBS:-$R/lib/desktop}; unset JAVA_TOOL_OPTIONS; mkdir -p "$O/cls"
javac -nowarn -d "$O/cls" -cp "$L/*" $(find "$R/src" -name '*.java') Drive.java 2>&1 | grep -v ^Note || true
(cd ../game; BLOOD_CC="$B/../ndk/clang" blood build bench.main -o "$O/bench")
cd "$R"; java_() { java -Dnoside=${NOSIDE:-false} "$@"; }
for k in 1 2 3; do
  java_ -cp "$O/cls:$L/*" com.jainz.offroad.Drive run "$B/drives.txt" 9 > "$O/java$k.txt"; "$O/bench" assets/world.bin assets/rocks.bin "$B/drives.txt" 9 > "$O/blood$k.txt"
  java_ -cp "$O/cls:$L/*" com.jainz.offroad.Drive run "$B/drives.txt" 9 keep > "$O/java_keep$k.txt"; "$O/bench" assets/world.bin assets/rocks.bin "$B/drives.txt" 9 keep > "$O/blood_keep$k.txt"
done
java_ -Dgrains=5 -cp "$O/cls:$L/*" com.jainz.offroad.Drive run "$B/drives.txt" 1 > "$O/java_grains.txt"
echo "== Java and Blood"; python3 "$B/compare.py" path "$O/java1.txt" "$O/blood1.txt"
echo "== Java and Java with other grains"; python3 "$B/compare.py" path "$O/java1.txt" "$O/java_grains.txt"
echo "== a step, ruts wiped before each round, so fine ground is made on the way"; python3 "$B/compare.py" time "$O"/java[1-3].txt -- "$O"/blood[1-3].txt
echo "== a step over ground already made"; python3 "$B/compare.py" time "$O"/java_keep[1-3].txt -- "$O"/blood_keep[1-3].txt
