package com.jainz.offroad;
/** Things that differ between the phone and the desktop test build. */
public interface Platform {
    /** Show a readable error instead of closing silently. */
    void fatal(String text);
    /** one line in the start-up log */
    void log(String line);
    /** Name of the device, for the info line. */
    String device();
}
