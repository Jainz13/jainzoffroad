#!/bin/bash
# compiles the game for the desktop into a new folder and remembers where it is
cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS; D=$(mktemp -d /tmp/offroad-desk-XXXXXX)
javac -nowarn -d "$D" -cp "lib/desktop/*" $(find src test -name '*.java') 2>&1 | grep -v "^Note"
[ "${PIPESTATUS[0]}" = 0 ] && echo "$D" > /tmp/offroad-desk.txt
