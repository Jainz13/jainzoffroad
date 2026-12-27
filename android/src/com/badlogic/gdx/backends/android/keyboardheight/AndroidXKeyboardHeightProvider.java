package com.badlogic.gdx.backends.android.keyboardheight;
/** Empty stand-in: the game never opens a keyboard, and the original needs AndroidX, which isn't in this build. */
public class AndroidXKeyboardHeightProvider implements KeyboardHeightProvider {
    public AndroidXKeyboardHeightProvider(android.app.Activity a) { }
    public void start() { }
    public void close() { }
    public void setKeyboardHeightObserver(KeyboardHeightObserver o) { }
    public int getKeyboardLandscapeHeight() { return 0; }
    public int getKeyboardPortraitHeight() { return 0; }
}
