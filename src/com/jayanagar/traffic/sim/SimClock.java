package com.jayanagar.traffic.sim;

import java.util.function.BooleanSupplier;

/**
 * Shared simulation clock. The engine thread advances it and calls
 * {@code notifyAll()}; signal controllers and the spawner {@code wait()} on it,
 * so pausing or speeding up the simulation automatically affects every thread.
 */
public class SimClock {
    private double now;
    private boolean paused = true;

    public synchronized double now() {
        return now;
    }

    public synchronized void advance(double dt) {
        if (dt <= 0) {
            return;
        }
        now += dt;
        notifyAll();
    }

    public synchronized void pause() {
        paused = true;
        notifyAll();
    }

    public synchronized void resume() {
        paused = false;
        notifyAll();
    }

    public synchronized boolean isPaused() {
        return paused;
    }

    /** Waits until simulation time reaches {@code target} or {@code stopEarly} becomes true. */
    public synchronized void waitUntil(double target, BooleanSupplier stopEarly) throws InterruptedException {
        while (now < target && !stopEarly.getAsBoolean()) {
            wait(200);
        }
    }

    /** Sleeps for the given number of simulated seconds. */
    public void sleep(double simSeconds) throws InterruptedException {
        double target = now() + simSeconds;
        waitUntil(target, () -> false);
    }

    public static String format(double seconds) {
        int t = (int) seconds;
        return String.format("%02d:%02d:%02d", t / 3600, (t / 60) % 60, t % 60);
    }
}
