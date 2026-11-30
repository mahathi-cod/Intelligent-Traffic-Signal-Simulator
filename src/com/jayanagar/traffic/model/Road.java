package com.jayanagar.traffic.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A named street (a "Main" runs north-south, a "Cross" runs east-west). */
public class Road {
    private final String name;
    private final boolean vertical;
    private final double coordinate;
    private final List<Lane> lanes = new ArrayList<>();

    public Road(String name, boolean vertical, double coordinate) {
        this.name = name;
        this.vertical = vertical;
        this.coordinate = coordinate;
    }

    void addLane(Lane lane) {
        lanes.add(lane);
    }

    public String getName() {
        return name;
    }

    public boolean isVertical() {
        return vertical;
    }

    /** x of a vertical road, y of a horizontal road. */
    public double getCoordinate() {
        return coordinate;
    }

    public List<Lane> getLanes() {
        return Collections.unmodifiableList(lanes);
    }
}
