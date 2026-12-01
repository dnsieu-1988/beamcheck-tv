package org.beamcheck.tv;

/** Interprets a bounded observation. Request acceptance alone never means success. */
final class WifiStartup {
    enum Outcome { STABLE, TURNED_OFF, NEVER_ENABLED, SYSTEM_UNKNOWN }

    static Outcome classify(boolean enabledAtEnd, long enabledForMs,
                            boolean transitioned, boolean systemUnknown) {
        if (systemUnknown) {
            return Outcome.SYSTEM_UNKNOWN;
        }
        if (enabledAtEnd) {
            return enabledForMs >= 3000 ? Outcome.STABLE : Outcome.SYSTEM_UNKNOWN;
        }
        return transitioned ? Outcome.TURNED_OFF : Outcome.NEVER_ENABLED;
    }

    private WifiStartup() {}
}
