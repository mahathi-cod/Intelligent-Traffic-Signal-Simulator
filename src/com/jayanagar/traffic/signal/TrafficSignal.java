package com.jayanagar.traffic.signal;

import com.jayanagar.traffic.exception.InvalidSignalStateException;
import com.jayanagar.traffic.model.Axis;
import com.jayanagar.traffic.model.LightColor;

/**
 * The signal heads of one junction. Only one axis can ever be non-red, and a
 * phase change must follow GREEN -> YELLOW -> ALL RED -> GREEN (other axis).
 *
 * The state is read by the engine, the UI and the console while the
 * controller thread writes it, so all access is synchronized. Every change
 * calls {@code notifyAll()} so threads waiting in {@link #awaitChange} wake up.
 */
public class TrafficSignal {

    public enum Phase {
        NS_GREEN(Axis.NS, LightColor.GREEN, "N-S Green", 'N'),
        NS_YELLOW(Axis.NS, LightColor.YELLOW, "N-S Amber", 'n'),
        EW_GREEN(Axis.EW, LightColor.GREEN, "E-W Green", 'E'),
        EW_YELLOW(Axis.EW, LightColor.YELLOW, "E-W Amber", 'e'),
        ALL_RED(null, LightColor.RED, "All Red", 'R');

        public final Axis axis;
        public final LightColor color;
        private final String label;
        private final char symbol;

        Phase(Axis axis, LightColor color, String label, char symbol) {
            this.axis = axis;
            this.color = color;
            this.label = label;
            this.symbol = symbol;
        }

        public String label() {
            return label;
        }

        public char symbol() {
            return symbol;
        }

        public static Phase green(Axis axis) {
            return axis == Axis.NS ? NS_GREEN : EW_GREEN;
        }

        public static Phase yellow(Axis axis) {
            return axis == Axis.NS ? NS_YELLOW : EW_YELLOW;
        }
    }

    private final String junctionCode;
    private Phase phase = Phase.ALL_RED;
    private double phaseStart;
    private double plannedDuration;
    private int transitions;

    public TrafficSignal(String junctionCode) {
        this.junctionCode = junctionCode;
    }

    public static boolean isLegalTransition(Phase from, Phase to) {
        return switch (from) {
            case NS_GREEN -> to == Phase.NS_GREEN || to == Phase.NS_YELLOW;
            case EW_GREEN -> to == Phase.EW_GREEN || to == Phase.EW_YELLOW;
            case NS_YELLOW, EW_YELLOW -> to == Phase.ALL_RED;
            case ALL_RED -> true;
        };
    }

    /** Changes the phase, or throws if the change would be unsafe. */
    public synchronized void setPhase(Phase next, double now, double duration) throws InvalidSignalStateException {
        if (!isLegalTransition(phase, next)) {
            throw new InvalidSignalStateException(junctionCode, phase, next);
        }
        phase = next;
        phaseStart = now;
        plannedDuration = duration;
        transitions++;
        notifyAll();
    }

    /** Emergency fallback used after an interlock violation: everything to red. */
    public synchronized void forceAllRed(double now) {
        phase = Phase.ALL_RED;
        phaseStart = now;
        plannedDuration = 0;
        transitions++;
        notifyAll();
    }

    /** Blocks until the phase differs from {@code known} or the timeout passes. */
    public synchronized Phase awaitChange(Phase known, long timeoutMillis) throws InterruptedException {
        long end = System.currentTimeMillis() + timeoutMillis;
        while (phase == known) {
            long left = end - System.currentTimeMillis();
            if (left <= 0) {
                break;
            }
            wait(left);
        }
        return phase;
    }

    public synchronized LightColor lightFor(Axis axis) {
        return phase.axis == axis ? phase.color : LightColor.RED;
    }

    public synchronized Phase getPhase() {
        return phase;
    }

    public synchronized double getPlannedDuration() {
        return plannedDuration;
    }

    public synchronized double remaining(double now) {
        return Math.max(0, phaseStart + plannedDuration - now);
    }

    public synchronized int getTransitions() {
        return transitions;
    }

    public String getJunctionCode() {
        return junctionCode;
    }
}
