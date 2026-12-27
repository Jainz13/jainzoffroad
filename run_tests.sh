#!/bin/bash
# compiles the game for the desktop and runs one test class: ./run_tests.sh PhysTest
cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS; C=/tmp/offroad-build/desk; mkdir -p $C
javac -nowarn -d $C -cp "lib/desktop/*" $(find src test -name '*.java') 2>&1 | grep -v -E "^Note" ; exec java -Xmx1500m -cp "$C:lib/desktop/*" "$@"
