package com.jayanagar.traffic.model;

import com.jayanagar.traffic.signal.TrafficSignal;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** A signalised 4-way junction where a Main meets a Cross. */
public class Intersection {
    private final int id;
    private final int row;
    private final int col;
    private final String mainRoad;
    private final String crossRoad;
    private final double x;
    private final double y;
    private final boolean landmark;
    private final TrafficSignal signal;
    private final Map<Direction, Lane> incoming = new EnumMap<>(Direction.class);
    private final Map<Direction, Lane> outgoing = new EnumMap<>(Direction.class);

    /** Axis on which an ambulance is approaching (written by the engine, read by the controller). */
    private volatile Axis priorityRequest;
    private volatile double lastGreenTime;
    private int boxOccupancy;

    public Intersection(int id, int row, int col, String mainRoad, String crossRoad,
                        double x, double y, boolean landmark) {
        this.id = id;
        this.row = row;
        this.col = col;
        this.mainRoad = mainRoad;
        this.crossRoad = crossRoad;
        this.x = x;
        this.y = y;
        this.landmark = landmark;
        this.signal = new TrafficSignal(getCode());
    }

    void addIncoming(Lane lane) {
        incoming.put(lane.getHeading(), lane);
    }

    void addOutgoing(Lane lane) {
        outgoing.put(lane.getHeading(), lane);
    }

    /** Lane arriving here while travelling in {@code heading}. */
    public Lane getIncoming(Direction heading) {
        return incoming.get(heading);
    }

    /** Lane leaving here in {@code heading}. */
    public Lane getOutgoing(Direction heading) {
        return outgoing.get(heading);
    }

    public Collection<Lane> getIncomingLanes() {
        return Collections.unmodifiableCollection(incoming.values());
    }

    public Collection<Lane> getOutgoingLanes() {
        return Collections.unmodifiableCollection(outgoing.values());
    }

    /** Number of vehicles queued at red/stop on the approaches of one axis. */
    public int queue(Axis axis) {
        int q = 0;
        for (Lane lane : incoming.values()) {
            if (lane.getHeading().axis() == axis) {
                q += lane.queueLength();
            }
        }
        return q;
    }

    public int approaching(Axis axis) {
        int n = 0;
        for (Lane lane : incoming.values()) {
            if (lane.getHeading().axis() == axis) {
                n += lane.approaching();
            }
        }
        return n;
    }

    public synchronized int getBoxOccupancy() {
        return boxOccupancy;
    }

    public synchronized void setBoxOccupancy(int boxOccupancy) {
        this.boxOccupancy = boxOccupancy;
    }

    public Axis getPriorityRequest() {
        return priorityRequest;
    }

    public void setPriorityRequest(Axis priorityRequest) {
        this.priorityRequest = priorityRequest;
    }

    public double getLastGreenTime() {
        return lastGreenTime;
    }

    public void setLastGreenTime(double lastGreenTime) {
        this.lastGreenTime = lastGreenTime;
    }

    public String getCode() {
        return "J" + (id + 1);
    }

    public String getName() {
        return mainRoad + " x " + crossRoad;
    }

    public String getShortName() {
        return getCode() + "  " + mainRoad.split(" ")[0] + " / " + crossRoad.split(" ")[0];
    }

    public int getId() {
        return id;
    }

    public int getRow() {
        return row;
    }

    public int getCol() {
        return col;
    }

    public String getMainRoad() {
        return mainRoad;
    }

    public String getCrossRoad() {
        return crossRoad;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public boolean isLandmark() {
        return landmark;
    }

    public TrafficSignal getSignal() {
        return signal;
    }

    @Override
    public String toString() {
        return getCode() + " " + getName();
    }
}
