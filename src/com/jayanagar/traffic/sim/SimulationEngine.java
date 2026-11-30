package com.jayanagar.traffic.sim;

import com.jayanagar.traffic.exception.GridlockException;
import com.jayanagar.traffic.model.Axis;
import com.jayanagar.traffic.model.Intersection;
import com.jayanagar.traffic.model.Lane;
import com.jayanagar.traffic.model.LightColor;
import com.jayanagar.traffic.model.RoadNetwork;
import com.jayanagar.traffic.model.vehicle.Vehicle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The physics thread: moves every vehicle, applies the signals, hands vehicles
 * from lane to lane, and advances the shared {@link SimClock}.
 */
public class SimulationEngine implements Runnable {
    private static final long FRAME_MS = 25;
    private static final double MAX_STEP = 0.1;
    private static final double TOW_IN_BOX_AFTER = 60;
    private static final double TOW_ANYWHERE_AFTER = 240;
    private static final double PRIORITY_RANGE = 260;
    private static final double TURN_RADIUS = 9;

    private final RoadNetwork network;
    private final SimClock clock;
    private final SimulationConfig config;
    private final Statistics stats;
    private final EventLog log;
    private final Random random = new Random();

    private volatile boolean running = true;
    private volatile List<VehicleSnapshot> snapshot = Collections.emptyList();
    private long stepCounter;
    private Thread thread;

    public SimulationEngine(RoadNetwork network, SimClock clock, SimulationConfig config,
                            Statistics stats, EventLog log) {
        this.network = network;
        this.clock = clock;
        this.config = config;
        this.stats = stats;
        this.log = log;
    }

    public void start() {
        thread = new Thread(this, "SimulationEngine");
        thread.setDaemon(true);
        thread.start();
    }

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
    public void run() {
        long last = System.nanoTime();
        while (running) {
            try {
                Thread.sleep(FRAME_MS);
            } catch (InterruptedException e) {
                break;
            }
            long now = System.nanoTime();
            double real = Math.min(0.1, (now - last) / 1e9);
            last = now;
            if (clock.isPaused()) {
                continue;
            }
            double remaining = real * config.getSpeed();
            try {
                while (remaining > 1e-9) {
                    double dt = Math.min(MAX_STEP, remaining);
                    step(dt);
                    remaining -= dt;
                }
            } catch (RuntimeException e) {
                log.warn("Engine error: " + e);
            }
            snapshot = buildSnapshot();
        }
    }

    /** Advances the whole network by {@code dt} simulated seconds. */
    void step(double dt) {
        long stepId = ++stepCounter;
        List<Intersection> junctions = network.getIntersections();
        Axis[] requests = new Axis[junctions.size()];

        for (Lane lane : network.getLanes()) {
            Vehicle leader = null;
            for (Vehicle v : lane.snapshot()) {
                if (v.getLane() != lane) {
                    continue;
                }
                if (v.markStep(stepId)) {
                    updateVehicle(v, lane, leader, dt, requests);
                }
                if (v.getLane() == lane) {
                    leader = v;
                }
            }
        }

        for (Intersection j : junctions) {
            int occupancy = 0;
            for (Lane in : j.getIncomingLanes()) {
                occupancy += in.countCommitted();
            }
            for (Lane out : j.getOutgoingLanes()) {
                occupancy += out.countInBox();
            }
            j.setBoxOccupancy(occupancy);
            j.setPriorityRequest(requests[j.getId()]);
        }
        clock.advance(dt);
    }

    private void updateVehicle(Vehicle v, Lane lane, Vehicle leader, double dt, Axis[] requests) {
        double obstacle = 1e9;
        if (leader != null) {
            obstacle = leader.getPos() - leader.getLength() - Lane.MIN_GAP - v.getPos();
        } else if (v.getNextLane() != null) {
            Vehicle last = v.getNextLane().lastVehicle();
            if (last != null && last != v) {
                obstacle = (lane.getLength() - v.getPos()) + (last.getPos() - last.getLength()) - Lane.MIN_GAP;
            }
        }

        Intersection j = lane.getTo();
        if (j != null && !v.isCommitted()) {
            double dist = lane.getStopLinePos() - v.getPos();
            if (v.hasPriority() && dist < PRIORITY_RANGE) {
                requests[j.getId()] = lane.getHeading().axis();
                // green corridor: also warn the junction after this one on the ambulance's route
                Lane next = v.getNextLane();
                if (next != null && next.getTo() != null
                        && dist + Lane.STOP_BACK + next.getStopLinePos() < PRIORITY_RANGE) {
                    requests[next.getTo().getId()] = next.getHeading().axis();
                }
            }
            if (!mayEnter(v, lane, j, dist)) {
                obstacle = Math.min(obstacle, dist);
            }
        }

        v.advance(dt, obstacle);

        if (j != null && !v.isCommitted() && v.getPos() > lane.getStopLinePos()) {
            v.setCommitted(true);
            stats.recordCrossing(j.getId());
            if (v.hasPriority() && j.getSignal().lightFor(lane.getHeading().axis()) == LightColor.RED) {
                log.info(v.describe() + " crossed " + j.getCode() + " against red (priority)");
            }
        }

        try {
            checkForGridlock(v, j);
        } catch (GridlockException e) {
            log.warn(e.getMessage());
            stats.recordTowed();
            lane.remove(v);
            return;
        }

        if (v.getPos() >= lane.getLength()) {
            transfer(v, lane);
        }
    }

    /** May this vehicle pass the stop line now? (green + room beyond the junction). */
    private boolean mayEnter(Vehicle v, Lane lane, Intersection j, double dist) {
        Lane next = v.getNextLane();
        boolean room = next == null || next.freeSpace() >= v.getLength() + RoadNetwork.ROAD_HALF + Lane.MIN_GAP;
        if (!room) {
            return false; // "don't block the box"
        }
        if (v.hasPriority()) {
            return true;
        }
        LightColor light = j.getSignal().lightFor(lane.getHeading().axis());
        if (light == LightColor.GREEN) {
            return true;
        }
        if (light == LightColor.YELLOW) {
            double brakingDistance = v.getSpeed() * v.getSpeed() / (2 * v.getDeceleration());
            return dist < brakingDistance; // too close to stop safely
        }
        return false;
    }

    private void checkForGridlock(Vehicle v, Intersection j) {
        if (v.isCommitted() && v.getStoppedFor() > TOW_IN_BOX_AFTER) {
            throw new GridlockException(v.describe() + " stuck in junction " + (j == null ? "" : j.getCode())
                    + " for " + (int) v.getStoppedFor() + " s - towed to clear the box");
        }
        if (v.getStoppedFor() > TOW_ANYWHERE_AFTER) {
            throw new GridlockException(v.describe() + " immobile for " + (int) v.getStoppedFor()
                    + " s on " + v.getLane().describe() + " - towed");
        }
    }

    private void transfer(Vehicle v, Lane lane) {
        double overshoot = v.getPos() - lane.getLength();
        Lane next = v.getNextLane();
        try {
            if (next == null) {
                stats.recordExit(v, clock.now());
                if (v.hasPriority()) {
                    log.info(v.describe() + " cleared the area in " + Math.round(v.getTravelTime())
                            + " s (stopped " + Math.round(v.getWaitTime()) + " s)");
                }
            } else {
                next.accept(v, overshoot, v.hasPriority() ? next.chooseClearest() : next.chooseNext(random));
            }
        } catch (GridlockException e) {
            stats.recordTowed();
            log.warn(e.getMessage() + " - " + v.describe() + " removed");
        } finally {
            lane.remove(v);
        }
    }

    // ------------------------------------------------------------ rendering

    private List<VehicleSnapshot> buildSnapshot() {
        List<VehicleSnapshot> out = new ArrayList<>();
        for (Lane lane : network.getLanes()) {
            for (Vehicle v : lane.snapshot()) {
                if (v.getLane() == lane) {
                    out.add(pose(v));
                }
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** Position and heading of a vehicle, with a smooth curve through turns. */
    private VehicleSnapshot pose(Vehicle v) {
        Lane lane = v.getLane();
        double p = v.getPos();
        Lane next = v.getNextLane();
        Lane prev = v.getPrevLane();
        double[] point;
        double angle;
        if (lane.getTo() != null && next != null && next.getHeading() != lane.getHeading()
                && p > lane.getLength() - TURN_RADIUS) {
            double t = (p - (lane.getLength() - TURN_RADIUS)) / (2 * TURN_RADIUS);
            double[][] b = bezier(lane, next, t);
            point = b[0];
            angle = Math.atan2(b[1][1], b[1][0]);
        } else if (prev != null && lane.getFrom() != null && prev.getHeading() != lane.getHeading()
                && p < TURN_RADIUS) {
            double t = 0.5 + Math.max(0, p) / (2 * TURN_RADIUS);
            double[][] b = bezier(prev, lane, t);
            point = b[0];
            angle = Math.atan2(b[1][1], b[1][0]);
        } else {
            point = lane.pointAt(p);
            angle = Math.atan2(lane.getHeading().dy, lane.getHeading().dx);
        }
        return new VehicleSnapshot(v.getId(), v.getType(), point[0], point[1], angle,
                v.getLength(), v.getWidth(), v.getHeight(), v.getColorIndex(), v.getSpeed(), v.hasPriority());
    }

    private static double[][] bezier(Lane in, Lane out, double t) {
        t = Math.max(0, Math.min(1, t));
        double[] p0 = in.pointAt(in.getLength() - TURN_RADIUS);
        double[] p2 = out.pointAt(TURN_RADIUS);
        double[] p1 = in.getHeading().dx == 0 ? new double[] {p0[0], p2[1]} : new double[] {p2[0], p0[1]};
        double u = 1 - t;
        double x = u * u * p0[0] + 2 * u * t * p1[0] + t * t * p2[0];
        double y = u * u * p0[1] + 2 * u * t * p1[1] + t * t * p2[1];
        double dx = 2 * u * (p1[0] - p0[0]) + 2 * t * (p2[0] - p1[0]);
        double dy = 2 * u * (p1[1] - p0[1]) + 2 * t * (p2[1] - p1[1]);
        return new double[][] {{x, y}, {dx, dy}};
    }

    public List<VehicleSnapshot> getSnapshot() {
        return snapshot;
    }
}
