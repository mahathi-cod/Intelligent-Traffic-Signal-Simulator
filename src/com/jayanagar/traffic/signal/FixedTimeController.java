package com.jayanagar.traffic.signal;

import com.jayanagar.traffic.model.Axis;
import com.jayanagar.traffic.model.Intersection;
import com.jayanagar.traffic.sim.EventLog;
import com.jayanagar.traffic.sim.SimClock;
import com.jayanagar.traffic.sim.SimulationConfig;
import com.jayanagar.traffic.sim.Statistics;

/** Classic pre-timed signal: the same green for each axis every cycle. */
public class FixedTimeController extends AbstractSignalController {

    public FixedTimeController(Intersection junction, SimClock clock, SimulationConfig config,
                               EventLog log, Statistics stats) {
        super(junction, clock, config, log, stats);
    }

    @Override
    public String getName() {
        return "Fixed-time";
    }

    @Override
    public double computeGreenTime(Axis axis) {
        return config.getGreenTime();
    }
}
