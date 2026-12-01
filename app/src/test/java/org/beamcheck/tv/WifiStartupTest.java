package org.beamcheck.tv;

public final class WifiStartupTest {
    public static void main(String[] args) {
        expect(WifiStartup.Outcome.STABLE, true, 3000, true, false);
        expect(WifiStartup.Outcome.SYSTEM_UNKNOWN, true, 2999, true, false);
        expect(WifiStartup.Outcome.TURNED_OFF, false, 0, true, false);
        expect(WifiStartup.Outcome.NEVER_ENABLED, false, 0, false, false);
        expect(WifiStartup.Outcome.SYSTEM_UNKNOWN, false, 0, true, true);
        System.out.println("Wi-Fi startup classification: 5 cases passed");
    }

    private static void expect(WifiStartup.Outcome expected, boolean on, long duration,
                               boolean transitioned, boolean unknown) {
        WifiStartup.Outcome actual = WifiStartup.classify(on, duration, transitioned, unknown);
        if (actual != expected) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
