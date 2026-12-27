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
    /** Pictures a second the player wants while driving: 30, 60 or 120. */
    default void rate(int fps) { }
    /** The most pictures a second this screen can show, 0 when that is not known. */
    default int hertz() { return 0; }
    /** What the manifest says. The desktop build reads that file itself. */
    default String version() { try { java.util.regex.Matcher m = java.util.regex.Pattern.compile("versionName=\"([^\"]+)").matcher(com.badlogic.gdx.Gdx.files.local("android/AndroidManifest.xml").readString()); return m.find() ? m.group(1) : "?"; } catch (RuntimeException e) { return "?"; } }
    /** 0: there is only one screen, 1: shown on the phone and there is another screen, 2: shown on the other screen. */
    default int screens() { return 0; }
    /** Take the picture to the other screen, or back. */
    default void otherScreen() { }
    /** Pixels at the left (0) and right (1) that a camera hole takes, and the radius of the screen's corners (2). */
    default int edge(int which) { return which == 0 ? com.badlogic.gdx.Gdx.graphics.getSafeInsetLeft() : which == 1 ? com.badlogic.gdx.Gdx.graphics.getSafeInsetRight() : 0; }
    /** What the controller should do from now on, see Feel. Strong says that the motors may be driven past Android too. */
    default void feel(Feel.Out o, boolean strong) { }
    /** The player switched stiff triggers on or off. Ask is true only when they did it just now, then Android may show its question. */
    default void stiff(boolean on, boolean ask) { }
    /** Plain words for the test page: 0 how the triggers are reached, 1 how the vibration is reached, 2 the last answer. */
    default String feelInfo(int which) { return which == 0 ? "Only on a phone with a PS5 controller" : which == 1 ? "Only on a phone" : "Nothing sent"; }
}
