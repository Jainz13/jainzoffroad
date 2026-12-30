#!/bin/bash
# Routes, offers, auto drive and whole jobs in Blood against the Java version. Prints the results of both where they differ, and the time to plan a way. Use: drives.sh [EMPTY FOLDER]
cd "$(dirname "$0")/../.."; unset JAVA_TOOL_OPTIONS; T=$(realpath -m "${1:-/tmp/offroad-drives}"); L=${LIBS:-lib/desktop}; mkdir -p "$T/cls"
javac -nowarn -d "$T/cls" -cp "$L/*" $(find src test blood/check -name '*.java') 2>&1 | grep -v ^Note; (cd blood/game && BLOOD_CC="$PWD/../ndk/clang" blood build drives.main -o "$T/drives") || exit 1
J="java -Dauto=true -Xmx1500m -cp $T/cls:$L/* com.jainz.offroad.Drives"; B="$T/drives assets/world.bin assets/rocks.bin"; set -f
both() { $J "$@" | grep -E "$K" > "$T/$N.java"; $B "$@" | grep -E "$K" > "$T/$N.blood"; echo "== $N: $(wc -l < "$T/$N.blood") lines"; diff "$T/$N.java" "$T/$N.blood" > "$T/$N.diff" && echo same || head -20 "$T/$N.diff"; }
K=. N=plan both plan; K=RESULT N=auto both auto 0,1,0 3,1,1 6,1,0
K=RESULT N=heavy both heavy 0,1,2,3,4,5,6,7,8,9,10,11,12,13 0; K=RESULT N=rough both heavy 0,1,2,4,10,13 1
K=RESULT N=jobs both job $(for h in 0 11 23 34 45 57; do for d in 0 1; do for o in 0 1 2 3 4; do echo $h,$d,$o,$((h % 9)); done; done; done)
grep -h "NOT\|FAIL\|ROLLED" "$T"/*.blood; $B saved; $J time; $B time
