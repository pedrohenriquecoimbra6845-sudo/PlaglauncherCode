// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo;

import java.util.HashSet;
import java.util.Set;

/**
 * Lines for the game log that start with "[Nucleo]". Each one is written only once, so the log is not flooded.
 * They say which parts of the mod really ran, which helps to find out why something does not show up.
 */
public final class NucleoLog {
    private NucleoLog() {
    }

    private static final Set<String> SAID = new HashSet<String>();

    /** Writes the line once for this key (later calls with the same key do nothing). */
    public static synchronized void once(String key, String message) {
        if (SAID.add(key)) {
            System.out.println("[Nucleo] " + message);
        }
    }
}
