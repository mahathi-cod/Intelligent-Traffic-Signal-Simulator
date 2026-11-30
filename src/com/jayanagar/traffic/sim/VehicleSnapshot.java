package com.jayanagar.traffic.sim;

import com.jayanagar.traffic.model.VehicleType;

/**
 * Immutable picture of one vehicle for the renderers. (x, y) is the front
 * bumper and {@code angle} the heading in radians (screen coordinates).
 */
public record VehicleSnapshot(int id, VehicleType type, double x, double y, double angle,
                              double length, double width, double height,
                              int colorIndex, double speed, boolean priority) {
}
