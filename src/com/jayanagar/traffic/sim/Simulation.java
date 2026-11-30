package com.jayanagar.traffic.sim;

import com.jayanagar.traffic.exception.InvalidSignalStateException;
import com.jayanagar.traffic.model.Intersection;
import com.jayanagar.traffic.model.RoadNetwork;
import com.jayanagar.traffic.model.VehicleType;
import com.jayanagar.traffic.model.vehicle.Vehicle;
import com.jayanagar.traffic.signal.ControllerMode;
import com.jayanagar.traffic.signal.SignalController;
import com.jayanagar.traffic.signal.TrafficSignal;
import com.jayanagar.traffic.signal.TrafficSignal.Phase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Facade that owns the network and all simulation threads:
 * 1 engine thread + 1 spawner thread + 9 signal-controller threads.
 * Used by both the console and the Swing front ends.
 */
public class Simulation {
    private static int instances = 0;

    private final SimulationConfig config;
    private final SimClock clock = new SimClock();
    private final RoadNetwork network = new RoadNetwork();
    private final EventLog log = new EventLog(clock);
    private final Statistics stats;
    private final SimulationEngine engine;
    private final VehicleSpawner spawner;
    private List<SignalController> controllers;
    private ControllerMode mode = ControllerMode.ADAPTIVE;
    private boolean started;
    private boolean shutdown;

    public Simulation() {
        this(new SimulationConfig());
    }

    public Simulation(SimulationConfig config) {
        this.config = config;
        this.stats = new Statistics(network.getIntersections().size());
        this.engine = new SimulationEngine(network, clock, config, stats, log);
        this.spawner = new VehicleSpawner(network, clock, config, stats, log);
        this.controllers = createControllers(mode);
        synchronized (Simulation.class) {
            instances++;
        }
    }

    private List<SignalController> createControllers(ControllerMode m) {
        List<SignalController> list = new ArrayList<>();
        for (Intersection j : network.getIntersections()) {
            list.add(m.create(j, clock, config, log, stats));
        }
        return list;
    }

    /** Starts the threads the first time, then just resumes the clock. */
    public synchronized void start() {
        if (shutdown) {
            return;
        }
        if (!started) {
            started = true;
            int seeded = spawner.seed(70);
            log.info("Seeded " + seeded + " vehicles across the network");
            engine.start();
            spawner.start();
            for (SignalController c : controllers) {
                c.start();
            }
            log.info("Simulation started: " + network.getIntersections().size() + " junctions, "
                    + mode.getLabel() + " signal control, " + (controllers.size() + 2) + " threads");
        } else if (clock.isPaused()) {
            log.info("Simulation resumed");
        }
        clock.resume();
    }

    public synchronized void pause() {
        if (started && !clock.isPaused()) {
            clock.pause();
            log.info("Simulation paused");
        }
    }

    public synchronized boolean isRunning() {
        return started && !shutdown && !clock.isPaused();
    }

    public synchronized boolean isStarted() {
        return started;
    }

    /** Swaps every junction to a different controller strategy at runtime. */
    public synchronized void setControllerMode(ControllerMode newMode) {
        if (newMode == mode) {
            return;
        }
        for (SignalController c : controllers) {
            c.stop();
        }
        controllers = createControllers(newMode);
        mode = newMode;
        if (started && !shutdown) {
            for (SignalController c : controllers) {
                c.start();
            }
        }
        log.info("Signal control switched to " + newMode.getLabel());
    }

    public Vehicle dispatchAmbulance() {
        Vehicle v = spawner.spawn(VehicleType.AMBULANCE);
        if (v == null) {
            log.warn("Ambulance could not enter: every chosen entry is congested, try again");
        }
        return v;
    }

    /**
     * Demonstrates the safety interlock: tries to give green to the
     * conflicting axis of a junction that is currently green/amber.
     */
    public String runSafetyInterlockTest() {
        for (Intersection j : network.getIntersections()) {
            TrafficSignal signal = j.getSignal();
            Phase current = signal.getPhase();
            if (current.axis == null) {
                continue;
            }
            Phase conflicting = Phase.green(current.axis.other());
            try {
                signal.setPhase(conflicting, clock.now(), 0);
                return "Unexpected: " + j.getCode() + " accepted " + conflicting.label();
            } catch (InvalidSignalStateException e) {
                stats.recordSafetyBlock();
                log.warn("Interlock test: " + e.getMessage() + " (request rejected, signal unchanged)");
                return e.getMessage();
            } finally {
                log.info("Interlock test done at " + j.getCode() + "; it still shows " + signal.getPhase().label());
            }
        }
        return "All junctions are in ALL RED right now; start the simulation and try again.";
    }

    public synchronized void shutdown() {
        if (shutdown) {
            return;
        }
        shutdown = true;
        clock.pause();
        engine.stop();
        spawner.stop();
        for (SignalController c : controllers) {
            c.stop();
        }
    }

    public static synchronized int getInstanceCount() {
        return instances;
    }

    public SimulationConfig getConfig() {
        return config;
    }

    public SimClock getClock() {
        return clock;
    }

    public RoadNetwork getNetwork() {
        return network;
    }

    public EventLog getLog() {
        return log;
    }

    public Statistics getStats() {
        return stats;
    }

    public SimulationEngine getEngine() {
        return engine;
    }

    public VehicleSpawner getSpawner() {
        return spawner;
    }

    public synchronized ControllerMode getControllerMode() {
        return mode;
    }

    public synchronized List<SignalController> getControllers() {
        return Collections.unmodifiableList(controllers);
    }
}
