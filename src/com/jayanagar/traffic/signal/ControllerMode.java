package com.jayanagar.traffic.signal;

import com.jayanagar.traffic.model.Intersection;
import com.jayanagar.traffic.sim.EventLog;
import com.jayanagar.traffic.sim.SimClock;
import com.jayanagar.traffic.sim.SimulationConfig;
import com.jayanagar.traffic.sim.Statistics;

/** Which signal-timing strategy the junctions use. */
public enum ControllerMode {
    FIXED("Fixed-time", "Every approach gets the same green each cycle."),
    ADAPTIVE("Adaptive", "Green follows queue length; empty approaches gap out early.");

    private final String label;
    private final String description;

    ControllerMode(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    public SignalController create(Intersection j, SimClock clock, SimulationConfig config,
                                   EventLog log, Statistics stats) {
        return switch (this) {
            case FIXED -> new FixedTimeController(j, clock, config, log, stats);
            case ADAPTIVE -> new AdaptiveController(j, clock, config, log, stats);
        };
    }

    @Override
    public String toString() {
        return label;
    }
}
