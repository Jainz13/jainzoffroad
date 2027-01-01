#!/bin/bash
# The world in Blood against the Java version: prints times of both and any number that differs. Needs lib/desktop (get_libs.sh). Use: compare.sh [EMPTY FOLDER]
set -e; cd "$(dirname "$0")/../.."; T=$(realpath -m "${1:-/tmp/offroad-compare}"); mkdir -p "$T/cls"
javac -nowarn -d "$T/cls" -cp "${LIBS:-lib/desktop}/*" $(find src test blood/check -name '*.java') blood/bench/Drive.java; java -Xmx2g -cp "$T/cls:${LIBS:-lib/desktop}/*" com.jainz.offroad.WorldDump "$T/java.txt"
export BLOOD_CC="$PWD/blood/ndk/clang"; (cd blood/game && blood build probe.main -o "$T/probe"); "$T/probe" assets/world.bin assets/rocks.bin "$T/blood.txt"; python3 blood/check/compare.py "$T/java.txt" "$T/blood.txt"
# what stands at the places, its walls and signs, and the lamps near each
java -cp "$T/cls:${LIBS:-lib/desktop}/*" com.jainz.offroad.PlaceDump "$T/places-java.txt"; (cd blood/game && blood build placeprobe.main -o "$T/placeprobe"); "$T/placeprobe" assets/world.bin assets/rocks.bin "$T/places-blood.txt"; python3 blood/check/compare.py "$T/places-java.txt" "$T/places-blood.txt"
