#!/bin/bash
# draws the game without a phone: ./shot.sh at=929,930,190 thr=.5 secs=3 out=/tmp/prev/a   (needs Mesa and Xvfb)
cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS; C=${C:-$(cat /tmp/offroad-desk.txt)}
exec xvfb-run -a -s "-screen 0 1920x1200x24" java -Xmx2g -cp "$C:assets:lib/desktop/*" com.jainz.offroad.Shot "$@"
