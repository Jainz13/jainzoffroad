#!/bin/bash
# The PS5 pad's bytes, buttons, what the hands feel and the sound: Java against Blood. Use: hands.sh [OUT_FOLDER]. LIBS as in ../bench/run.sh
set -e; cd "$(dirname "$0")"; B=$PWD; R=$(realpath ../..); O=$(realpath -m "${1:-/tmp/blood-hands}"); L=${LIBS:-$R/lib/desktop}; unset JAVA_TOOL_OPTIONS; mkdir -p "$O/cls"
javac -nowarn -d "$O/cls" -cp "$L/*" $(find "$R/src" -name '*.java') ../bench/Drive.java HandsCheck.java 2>&1 | grep -v ^Note || true
(cd "$R"; java -cp "$O/cls:$L/*" com.jainz.offroad.HandsCheck "$B/../bench/drives.txt" "$O")
(cd ../game; BLOOD_CC="$B/../ndk/clang" blood build handsprobe.main -o "$O/probe"); "$O/probe" "$O"; python3 sound.py "$O"
