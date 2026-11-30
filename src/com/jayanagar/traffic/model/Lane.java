package com.jayanagar.traffic.model;

import com.jayanagar.traffic.exception.GridlockException;
import com.jayanagar.traffic.model.vehicle.Vehicle;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;

/**
 * One directed lane between two nodes (a junction or the edge of the map).
 * Traffic keeps to the LEFT, as in India.
 *
 * The vehicle queue is shared between the spawner thread (adds vehicles),
 * the engine thread (moves/removes them) and the UI/controller threads
 * (read queue lengths), so every access is synchronized on the lane.
 */
public class Lane {
    /** Lateral distance of the lane centre from the road centre line. */
    public static final double LANE_OFFSET = 3.5;
    /** Distance of the stop line back from the junction centre. */
    public static final double STOP_BACK = 11.0;
    /** Minimum bumper-to-bumper gap between vehicles. */
    public static final double MIN_GAP = 2.0;

    private static int nextId = 0;

    private final int id;
    private final Road road;
    private final Direction heading;
    private final double startX;
    private final double startY;
    private final double length;
    private final Intersection from;
    private final Intersection to;
    /** Head of the list is the vehicle furthest along the lane. */
    private final LinkedList<Vehicle> vehicles = new LinkedList<>();

    public Lane(Road road, Direction heading, double startX, double startY, double length,
                Intersection from, Intersection to) {
        this.id = allocateId();
        this.road = road;
        this.heading = heading;
        this.startX = startX;
        this.startY = startY;
        this.length = length;
        this.from = from;
        this.to = to;
    }

    private static synchronized int allocateId() {
        return nextId++;
    }

    /** World position of a point {@code pos} metres along this lane. */
    public double[] pointAt(double pos) {
        double offX = heading.dy * LANE_OFFSET;
        double offY = -heading.dx * LANE_OFFSET;
        return new double[] {startX + heading.dx * pos + offX, startY + heading.dy * pos + offY};
    }

    public double getStopLinePos() {
        return to == null ? length : length - STOP_BACK;
    }

    // ---------------------------------------------------------------- queue

    /** Puts a vehicle on this lane at {@code pos}. Throws if the lane is backed up to that point. */
    public synchronized void accept(Vehicle v, double pos, Lane next) {
        if (!vehicles.isEmpty() && freeSpace() < pos) {
            throw new GridlockException(describe() + " is blocked");
        }
        v.placeOn(this, pos, next);
        vehicles.addLast(v);
    }

    /**
     * Inserts a vehicle part-way along the lane (used to pre-populate the map),
     * keeping the queue ordered. Returns false if it would overlap a neighbour.
     */
    public synchronized boolean insert(Vehicle v, double pos, Lane next) {
        int index = 0;
        while (index < vehicles.size() && vehicles.get(index).getPos() > pos) {
            index++;
        }
        if (index > 0) {
            Vehicle ahead = vehicles.get(index - 1);
            if (ahead.getPos() - ahead.getLength() - MIN_GAP < pos) {
                return false;
            }
        }
        if (index < vehicles.size()) {
            Vehicle behind = vehicles.get(index);
            if (pos - v.getLength() - MIN_GAP < behind.getPos()) {
                return false;
            }
        }
        if (pos - v.getLength() < 0) {
            return false;
        }
        v.placeOn(this, pos, next);
        vehicles.add(index, v);
        return true;
    }

    public synchronized boolean remove(Vehicle v) {
        return vehicles.remove(v);
    }

    public synchronized List<Vehicle> snapshot() {
        return new ArrayList<>(vehicles);
    }

    public synchronized Vehicle lastVehicle() {
        return vehicles.peekLast();
    }

    public synchronized int size() {
        return vehicles.size();
    }

    public synchronized void clear() {
        vehicles.clear();
    }

    /** Free road from the lane start to the rear of the last vehicle. */
    public synchronized double freeSpace() {
        Vehicle last = vehicles.peekLast();
        return last == null ? length : last.getPos() - last.getLength();
    }

    public synchronized boolean hasRoomFor(double vehicleLength) {
        return freeSpace() >= vehicleLength + MIN_GAP;
    }

    /** Vehicles stopped / crawling behind the stop line. */
    public synchronized int queueLength() {
        if (to == null) {
            return 0;
        }
        double stop = getStopLinePos();
        int q = 0;
        for (Vehicle v : vehicles) {
            if (!v.isCommitted() && v.getSpeed() < 1.0 && v.getPos() > stop - 100) {
                q++;
            }
        }
        return q;
    }

    /** Vehicles still moving towards the stop line (used by the adaptive gap-out rule). */
    public synchronized int approaching() {
        if (to == null) {
            return 0;
        }
        double stop = getStopLinePos();
        int n = 0;
        for (Vehicle v : vehicles) {
            if (!v.isCommitted() && v.getSpeed() >= 1.0 && v.getPos() > stop - 60) {
                n++;
            }
        }
        return n;
    }

    /** Vehicles that have passed the stop line and are inside the junction box. */
    public synchronized int countCommitted() {
        int n = 0;
        for (Vehicle v : vehicles) {
            if (v.isCommitted()) {
                n++;
            }
        }
        return n;
    }

    /** Vehicles at the start of this lane whose rear is still inside the junction box. */
    public synchronized int countInBox() {
        if (from == null) {
            return 0;
        }
        int n = 0;
        for (Vehicle v : vehicles) {
            if (v.getPos() - v.getLength() < RoadNetwork.ROAD_HALF) {
                n++;
            }
        }
        return n;
    }

    /** Rough occupancy 0..1 (one vehicle per 7 m is "full"). */
    public synchronized double density() {
        return Math.min(1.0, vehicles.size() * 7.0 / length);
    }

    /** Picks where a vehicle on this lane goes next: mostly straight, sometimes a turn. */
    public Lane chooseNext(Random random) {
        if (to == null) {
            return null;
        }
        double roll = random.nextDouble();
        Direction pref = roll < 0.66 ? heading : roll < 0.84 ? heading.left() : heading.right();
        Lane lane = to.getOutgoing(pref);
        if (lane == null) {
            lane = to.getOutgoing(heading);
        }
        if (lane == null) {
            lane = to.getOutgoing(heading.left());
        }
        if (lane == null) {
            lane = to.getOutgoing(heading.right());
        }
        return lane;
    }

    /** Route choice for emergency vehicles: the exit with the most free road (straight on a tie). */
    public Lane chooseClearest() {
        if (to == null) {
            return null;
        }
        Lane best = null;
        double bestSpace = -1;
        for (Direction d : new Direction[] {heading, heading.left(), heading.right()}) {
            Lane lane = to.getOutgoing(d);
            if (lane != null) {
                double space = lane.freeSpace() - lane.size() * 3.0;
                if (space > bestSpace + 1e-6) {
                    best = lane;
                    bestSpace = space;
                }
            }
        }
        return best;
    }

    public String describe() {
        return road.getName() + " (" + heading.name().charAt(0) + heading.name().substring(1).toLowerCase() + "-bound)";
    }

    // -------------------------------------------------------------- getters

    public int getId() {
        return id;
    }

    public Road getRoad() {
        return road;
    }

    public Direction getHeading() {
        return heading;
    }

    public double getLength() {
        return length;
    }

    public Intersection getFrom() {
        return from;
    }

    public Intersection getTo() {
        return to;
    }

    @Override
    public String toString() {
        return describe();
    }
}
