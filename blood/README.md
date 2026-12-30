# Offroad in Blood

The game is being rewritten in [Blood](https://github.com/anomalyco/blood) (0.0.28, a language that is still being made). It installs beside the Java version, as "Offroad Blood", until it does everything that one does.

- `game/`: the game, in Blood. `app.blood` holds what the phone calls.
- `android/`: the thin part Android needs in Java: a window, a drawing thread, and what only Java can reach.
- `build_lib.sh phone|desk OUT.so`, `build_apk.sh [LIB]`: the library, and the signed app around it. `prebuilt/` holds the library in the app that was sent out.
- `ndk/`: links the phone's library on a computer without Android's build kit. With `ANDROID_NDK_HOME` set it isn't used.
- `tools/desk.py`: runs the same library on a computer without a screen and saves pictures.
- `tools/emulator.sh`: the test on an Android emulator.

It uses the shaders and data in `../assets`, the same as the Java version.
