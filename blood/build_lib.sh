#!/bin/bash
# Builds the game's library with Blood. Use: build_lib.sh phone|desk OUT.so
set -e; cd "$(dirname "$0")"; mkdir -p "$(dirname "$2")"; O=$(realpath -m "$2"); if [ -z "$ANDROID_NDK_HOME" ] || [ "$1" = desk ]; then export BLOOD_CC="$PWD/ndk/clang"; fi
if [ "$1" = phone ]; then
  if [ -z "$ANDROID_NDK_HOME" ]; then export BLOOD_STAND_INS=${BLOOD_STAND_INS:-/tmp/blood-stand-ins}; [ -f "$BLOOD_STAND_INS/libgcc.a" ] || ndk/stand_ins.sh "$BLOOD_STAND_INS"; fi
  cd game; blood build offroad --emit cdylib --target android-arm64 -o "$O"
else cd game; blood build offroad --emit cdylib -o "$O"; fi
