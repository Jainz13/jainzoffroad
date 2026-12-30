package com.jainz.blood;
/** The game itself, written in Blood. Only plain numbers go across. What each one does stands in game/app.blood. */
final class Native {
    static { System.loadLibrary("offroad"); }
    // the drawing thread
    static native long open(int fd, long at, int log); static native long mail(long game); static native int start(long game);
    static native int frame(long game, int w, int h, float dt); static native int state(long game);
    static native void touch(long game, int finger, int action, float x, float y); static native void key(long game, int code, int down); static native void axis(long game, int id, float v);
    static native void edges(long game, float left, float right, float corner); static native void demo(long game);
    static native void pause(long game); static native void resume(long game); static native void close(long game);
    /** after a 0, on the same thread: writes the reason into the log */
    static native void why(int log);
    // the thread that makes land
    static native long crew(int fd, long at, int log, long mail); static native int work(long crew); static native void home(long crew);
}
