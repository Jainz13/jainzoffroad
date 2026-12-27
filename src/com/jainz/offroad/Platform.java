package com.jainz.offroad;
/** Things that differ between the phone and the desktop test build. */
public interface Platform {
    /** Show a readable error instead of closing silently. */
    void fatal(String text);
    /** one line in the start-up log */
    void log(String line);
    /** Name of the device, for the info line. */
    String device();
    /** Can this phone feel how it is held? */
    default boolean canTilt() { return false; }
    /** Send the phone's angle to this, or stop with null. */
    default void tilt(TiltSteer to) { }
    /** Draw on the whole screen (0), or only on a 16:9 part in its middle (1). */
    default void shape(int s) { }
    /** 0: there is only one screen, 1: shown on the phone and there is another screen, 2: shown on the other screen. */
    default int screens() { return 0; }
    /** Take the picture to the other screen, or back. */
    default void otherScreen() { }
    /** Pixels at the left (0) and right (1) that a camera hole takes, and the radius of the screen's corners (2). */
    default int edge(int which) { return which == 0 ? com.badlogic.gdx.Gdx.graphics.getSafeInsetLeft() : which == 1 ? com.badlogic.gdx.Gdx.graphics.getSafeInsetRight() : 0; }
}
