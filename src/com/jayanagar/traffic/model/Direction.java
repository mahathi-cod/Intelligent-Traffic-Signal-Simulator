package com.jayanagar.traffic.model;

/**
 * Compass heading of a vehicle / lane. Screen coordinates are used, so
 * NORTH means "up" (negative y) and SOUTH means "down" (positive y).
 */
public enum Direction {
    NORTH(0, -1, "N"),
    SOUTH(0, 1, "S"),
    EAST(1, 0, "E"),
    WEST(-1, 0, "W");

    public final int dx;
    public final int dy;
    public final String symbol;

    Direction(int dx, int dy, String symbol) {
        this.dx = dx;
        this.dy = dy;
        this.symbol = symbol;
    }

    public Direction opposite() {
        return switch (this) {
            case NORTH -> SOUTH;
            case SOUTH -> NORTH;
            case EAST -> WEST;
            case WEST -> EAST;
        };
    }

    /** Direction after turning left (India drives on the left, so this is the "easy" turn). */
    public Direction left() {
        return switch (this) {
            case NORTH -> WEST;
            case WEST -> SOUTH;
            case SOUTH -> EAST;
            case EAST -> NORTH;
        };
    }

    public Direction right() {
        return left().opposite();
    }

    /** Which signal axis controls vehicles travelling in this direction. */
    public Axis axis() {
        return dx == 0 ? Axis.NS : Axis.EW;
    }
}
