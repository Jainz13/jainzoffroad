package com.jainz.blood;
/** The game itself, written in Blood. Only plain numbers go across. All of it comes in through game/door.blood; what each one does stands in game/app.blood. */
final class Native {
    static { System.loadLibrary("offroad"); }
    // the drawing thread
    static native long open(int fd, long at, int log); static native long mail(long game); static native int start(long game);
    static native int frame(long game, int w, int h, float dt); static native int state(long game);
    static native void touch(long game, int finger, int action, float x, float y); static native void key(long game, int code, int down); static native void axis(long game, int id, float v);
    static native void edges(long game, float left, float right, float corner); static native void demo(long game); static native void safe(long game);
    static native void pause(long game); static native void resume(long game); static native void close(long game);
    // hands, ears and other screens, all on the drawing thread; game/hands.blood says what the numbers mean
    static native int wish(long game); static native long feel(long game, int which); static native void tell(long game, int what, int value); static native void word(long game, int what, int part, long eight);
    static native void range(long game, int axis, float min, float max, float flat); static native void pad(long game, int vendor, int keyC); static native void lean(long game, int kind, float x, float y, float z, float w, int turn, float dt);
    static native int back(long game); static native long ears(long game); static native void save_file(long game, int fd);
    // any thread: a message for the PS5 pad as 156 letters into a pipe
    static native int report(int fd, int seq, long gas, long brake, int heavy, int light);
    // the sound thread
    static native long mixer(int rate, long box); static native int mix(long mixer, int fd, int samples, int hush); static native void mute(long mixer);
    // the thread that makes land
    static native long crew(int fd, long at, int log, long mail); static native int work(long crew); static native void home(long crew);
}
