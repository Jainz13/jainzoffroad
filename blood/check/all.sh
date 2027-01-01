#!/bin/bash
# The long play session in independent parts, three at a time. Use: all.sh LIB PACK OUT_FOLDER [PART...]
L=$(realpath "$1"); P=$(realpath "$2"); mkdir -p "$3"; O=$(realpath "$3"); shift 3; cd "$(dirname "$0")"; export LP_NUM_THREADS=1 L P O
[ $# = 0 ] && set -- garage,workshop drive,job,saved rescue,mission fuel,damage auto spawn settings demo pad
one() { k=${1//,/-}; export MESA_SHADER_CACHE_DIR=/tmp/mesa-$k; mkdir -p $MESA_SHADER_CACHE_DIR; if [ $1 = pad ]; then timeout 400 python3 pad.py $L $P; else ONLY=$1 timeout 400 python3 play.py $L $P; fi > $O/$k.txt 2>&1; echo "$1: exit $?, $(tail -1 $O/$k.txt | cut -c1-200)"; grep FAIL $O/$k.txt | cut -c1-260; }
export -f one; printf '%s\n' "$@" | xargs -P 3 -I{} bash -c 'one {}'
