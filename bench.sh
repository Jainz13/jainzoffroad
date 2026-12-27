#!/bin/bash
# measures the drawing without a phone, see test/Bench.java: ./bench.sh q=1 wx=0,2 at=0,1,2 pics=/abs/folder   (needs Mesa and Xvfb)
cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS; C=${C:-$(cat .desk)}
exec xvfb-run -a -s "-screen 0 1920x1200x24" java -Xmx2g -cp "$C:assets:lib/desktop/*" com.jainz.offroad.Bench "$@"
