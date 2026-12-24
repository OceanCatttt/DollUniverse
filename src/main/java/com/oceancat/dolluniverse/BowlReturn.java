package com.oceancat.dolluniverse;

/** Per-doll recovery window. Only count active movement attempts as stalled. */
final class BowlReturn {
    private int age, stalled, retry;
    private double best = Double.POSITIVE_INFINITY;
    private boolean pending;
    boolean pending() { return pending; }
    void begin(boolean enabled) {
        pending = enabled;
        age = stalled = retry = 0;
        best = Double.POSITIVE_INFINITY;
    }
    boolean tick(double distance, boolean visible, boolean walkingHome) {
        if (!pending) return false;
        if (distance <= 3 && visible) {
            pending = false;
            return false;
        }
        ++age;
        if (!walkingHome || distance <= best - .45) {
            best = distance;
            stalled = 0;
        } else ++stalled;
        if (age < retry || (age < 160 && stalled < 60)) return false;
        retry = age + 20;
        return true;
    }
}
