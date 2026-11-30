package com.jayanagar.traffic.signal;

import com.jayanagar.traffic.exception.InvalidSignalStateException;
import com.jayanagar.traffic.model.Axis;
import com.jayanagar.traffic.model.Intersection;
import com.jayanagar.traffic.model.LightColor;
import com.jayanagar.traffic.signal.TrafficSignal.Phase;
import com.jayanagar.traffic.sim.EventLog;
import com.jayanagar.traffic.sim.SimClock;
import com.jayanagar.traffic.sim.SimulationConfig;
import com.jayanagar.traffic.sim.Statistics;

/**
 * Runs the GREEN -> AMBER -> ALL RED cycle for one junction on a dedicated
 * thread. Subclasses decide how long each green lasts
 * ({@link #computeGreenTime}) and when to cut it short
 * ({@link #shouldEndGreenEarly}).
 */
public abstract class AbstractSignalController implements SignalController {
    protected static final double MAX_CLEARANCE = 6.0;
    protected static final double MIN_PRIORITY_GREEN = 0.0;
    protected static final double MAX_PRIORITY_EXTENSION = 30.0;
    /** Shortened amber / all-red used when switching for an ambulance (pre-emption). */
    protected static final double PREEMPT_YELLOW = 2.0;
    protected static final double PREEMPT_ALL_RED = 1.0;
    protected static final double PREEMPT_MAX_CLEARANCE = 2.5;

    protected final Intersection junction;
    protected final TrafficSignal signal;
    protected final SimClock clock;
    protected final SimulationConfig config;
    protected final EventLog log;
    protected final Statistics stats;

    private volatile boolean running = true;
    private Thread thread;
    private volatile int cycles;

    protected AbstractSignalController(Intersection junction, SimClock clock, SimulationConfig config,
                                       EventLog log, Statistics stats) {
        this.junction = junction;
        this.signal = junction.getSignal();
        this.clock = clock;
        this.config = config;
        this.log = log;
        this.stats = stats;
    }

    @Override
    public void start() {
        thread = new Thread(this, "Signal-" + junction.getCode());
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
            try {
                thread.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public final void run() {
        Axis axis = startingAxis();
        try {
            settleToAllRed();
            while (running) {
                final Axis green = axis;
                double greenTime = computeGreenTime(green);
                junction.setLastGreenTime(greenTime);
                final double start = clock.now();
                transition(Phase.green(green), greenTime);
                clock.waitUntil(start + greenTime,
                        () -> !running || shouldEndGreenEarly(green, clock.now() - start));
                // keep the green while an ambulance is still coming on this axis
                clock.waitUntil(clock.now() + MAX_PRIORITY_EXTENSION,
                        () -> !running || junction.getPriorityRequest() != green);
                if (!running) {
                    break;
                }
                Axis request = junction.getPriorityRequest();
                boolean preempt = request != null && request != green;
                if (preempt) {
                    log.warn(junction.getCode() + ": ambulance approaching on " + request.label()
                            + " - pre-empting " + green.label() + " green");
                }
                final double yellow = preempt ? Math.min(PREEMPT_YELLOW, config.getYellowTime()) : config.getYellowTime();
                final double allRed = preempt ? Math.min(PREEMPT_ALL_RED, config.getAllRedTime()) : config.getAllRedTime();
                final double maxClear = preempt ? PREEMPT_MAX_CLEARANCE : MAX_CLEARANCE;
                transition(Phase.yellow(green), yellow);
                clock.sleep(yellow);
                if (!running) {
                    break;
                }
                transition(Phase.ALL_RED, allRed);
                final double redStart = clock.now();
                clock.waitUntil(redStart + maxClear, () -> !running
                        || (clock.now() - redStart >= allRed && junction.getBoxOccupancy() == 0));
                axis = chooseNextAxis(green);
                cycles++;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** First axis to serve: continue from the current state, or stagger neighbouring junctions. */
    private Axis startingAxis() {
        Phase p = signal.getPhase();
        if (p.axis != null) {
            return p.axis.other();
        }
        return (junction.getRow() + junction.getCol()) % 2 == 0 ? Axis.NS : Axis.EW;
    }

    /** Brings a signal left green/amber by a previous controller safely to ALL RED. */
    private void settleToAllRed() throws InterruptedException {
        Phase p = signal.getPhase();
        if (p.color == LightColor.GREEN) {
            transition(Phase.yellow(p.axis), config.getYellowTime());
            clock.sleep(config.getYellowTime());
        }
        if (signal.getPhase() != Phase.ALL_RED) {
            transition(Phase.ALL_RED, config.getAllRedTime());
            clock.sleep(config.getAllRedTime());
        }
    }

    /** Requests a phase change through the safety interlock. */
    protected final void transition(Phase next, double duration) {
        try {
            signal.setPhase(next, clock.now(), duration);
        } catch (InvalidSignalStateException e) {
            log.warn(e.getMessage() + " -> forcing ALL RED");
            stats.recordSafetyBlock();
            signal.forceAllRed(clock.now());
        } finally {
            stats.recordPhaseChange();
        }
    }

    /** Default rule: end the green early only for an ambulance waiting on the other axis. */
    protected boolean shouldEndGreenEarly(Axis green, double elapsed) {
        Axis request = junction.getPriorityRequest();
        return request != null && request != green && elapsed >= MIN_PRIORITY_GREEN;
    }

    protected Axis chooseNextAxis(Axis last) {
        Axis request = junction.getPriorityRequest();
        return request != null ? request : last.other();
    }

    @Override
    public Intersection getIntersection() {
        return junction;
    }

    @Override
    public int getCycles() {
        return cycles;
    }

    @Override
    public String toString() {
        return getName() + " @ " + junction.getCode();
    }
}
