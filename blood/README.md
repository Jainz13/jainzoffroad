# Offroad in Blood

The game is being rewritten in [Blood](https://github.com/anomalyco/blood) (0.0.28, a language that is still being made). It installs beside the Java version, as "Offroad Blood", until it does everything that one does.

- `game/`: the game, in Blood. `app.blood` holds what the phone calls.
- `android/`: the thin part Android needs in Java: a window, a drawing thread, and what only Java can reach.
- `build_lib.sh phone|desk OUT.so`, `build_apk.sh [LIB]`: the library, and the signed app around it. `prebuilt/` holds the library in the app that was sent out.
- `ndk/`: links the phone's library on a computer without Android's build kit. With `ANDROID_NDK_HOME` set it isn't used.
- `tools/desk.py`: runs the same library on a computer without a screen and saves pictures.
- `tools/emulator.sh`: the test on an Android emulator: the demo to its end, other screen shapes, home and back.
- `check/names.sh`: do the shell and the library know the same calls? `build_apk.sh` stops when not.
- `tools/emulator.sh`: the test on an Android emulator. The game plays itself there (`game/demo.blood`).
- `check/play.py LIB PACK [PICTURE_PREFIX]`: one long play session through everything, PASS and FAIL lines. `ONLY=job,rescue` for parts of it.

It uses the shaders and data in `../assets`, the same as the Java version.

## Hands and ears
`hands.blood` holds the calls, `Native.java` their Java side. Pad, tilt and fingers wait in `Post` and are handed over just before each picture. A trigger's effect is one number (`padreport`), so what the hands feel crosses as three numbers a picture; the 78 bytes for the pad are packed and signed in Blood and read by the shell from a pipe. The sound is reckoned in Blood on the shell's sound thread, 10 ms at a time, and goes through a pipe too: the thread that writes it reads it straight back, so it adds no waiting, and Blood needs no way into Java's memory. 30 to 50 ms wait in Android's player. `check/hands.sh` compares all this with the Java version, `check/pad.py` plays the game with a made-up pad.

## When something breaks
Every call comes in through `door.blood`. A fault in Blood ends only that call and gives 0; its reason is gone with the next call, so the door writes it down at once, on the error stream, which the shell joins to `blood.log`. `Main` ends the game then, and `StartActivity` (a process of its own, as in the Java version) shows the reason and the last steps, to copy, and offers a safe start with the simplest picture. New calls need a line in the door and in `Native.java`.
