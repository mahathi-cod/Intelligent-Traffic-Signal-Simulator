package com.jayanagar.traffic.signal;

import com.jayanagar.traffic.model.Axis;
import com.jayanagar.traffic.model.Intersection;
import com.jayanagar.traffic.sim.EventLog;
import com.jayanagar.traffic.sim.SimClock;
import com.jayanagar.traffic.sim.SimulationConfig;
import com.jayanagar.traffic.sim.Statistics;

/**
 * "Intelligent" density-based controller. Green time grows with the queue on
 * the axis being served, and the green "gaps out" early once that axis is
 * empty while the other axis has vehicles waiting.
 */
public class AdaptiveController extends FixedTimeController {
    private static final double SECONDS_PER_VEHICLE = 2.2;

    public AdaptiveController(Intersection junction, SimClock clock, SimulationConfig config,
                              EventLog log, Statistics stats) {
        super(junction, clock, config, log, stats);
    }

    @Override
    public String getName() {
        return "Adaptive";
    }

    @Override
    public double computeGreenTime(Axis axis) {
        int queue = junction.queue(axis) + junction.approaching(axis) / 2;
        int other = junction.queue(axis.other());
        double green = config.getMinGreen() + SECONDS_PER_VEHICLE * queue;
        if (queue == 0 && other > 0) {
            green = config.getMinGreen();
        }
        return Math.max(config.getMinGreen(), Math.min(config.getMaxGreen(), green));
    }

    @Override
    protected boolean shouldEndGreenEarly(Axis green, double elapsed) {
        if (super.shouldEndGreenEarly(green, elapsed)) {
            return true;
        }
        return elapsed >= config.getMinGreen()
                && junction.queue(green) == 0
                && junction.approaching(green) == 0
                && junction.queue(green.other()) > 0;
    }
}
