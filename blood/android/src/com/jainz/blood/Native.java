package com.jainz.blood;
/** The game itself, written in Blood. Only plain numbers go across. */
final class Native {
    static { System.loadLibrary("offroad"); }
    static native long open(int fd, long at, int log);
    static native int start(long game);
    static native int frame(long game, int w, int h, float dt);
}
