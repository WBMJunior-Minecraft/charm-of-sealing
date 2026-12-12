package net.wbmjunior.charmofsealing.client.screen;

/** Lenient clamps: unlike Math.clamp they never throw when the bounds cross. 26.4 removed Mth.clamp. */
final class Clamp {
    private Clamp() {}

    static int of(int value, int min, int max) {
        return value < min ? min : Math.min(value, max);
    }

    static double of(double value, double min, double max) {
        return value < min ? min : Math.min(value, max);
    }
}
