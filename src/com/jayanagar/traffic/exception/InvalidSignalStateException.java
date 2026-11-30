package com.jayanagar.traffic.exception;

import com.jayanagar.traffic.signal.TrafficSignal.Phase;

/**
 * Checked exception thrown by the signal safety interlock when someone tries an
 * illegal phase change, e.g. jumping straight from North-South GREEN to
 * East-West GREEN (which would give two conflicting greens).
 */
public class InvalidSignalStateException extends Exception {
    private final String junction;
    private final Phase from;
    private final Phase to;

    public InvalidSignalStateException(String junction, Phase from, Phase to) {
        super("Safety interlock at " + junction + ": illegal change " + from.label() + " -> " + to.label());
        this.junction = junction;
        this.from = from;
        this.to = to;
    }

    public String getJunction() {
        return junction;
    }

    public Phase getFrom() {
        return from;
    }

    public Phase getTo() {
        return to;
    }
}
