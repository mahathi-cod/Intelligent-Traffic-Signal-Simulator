package com.jayanagar.traffic.model;

/** A rectangular city block bounded by roads (or by the edge of the map). */
public final class Block {
    public final int bi;
    public final int bj;
    public final double x0;
    public final double y0;
    public final double x1;
    public final double y1;
    public final BlockKind kind;
    public final String name;

    public Block(int bi, int bj, double x0, double y0, double x1, double y1, BlockKind kind, String name) {
        this.bi = bi;
        this.bj = bj;
        this.x0 = x0;
        this.y0 = y0;
        this.x1 = x1;
        this.y1 = y1;
        this.kind = kind;
        this.name = name;
    }

    public double width() {
        return x1 - x0;
    }

    public double height() {
        return y1 - y0;
    }

    public double centerX() {
        return (x0 + x1) / 2;
    }

    public double centerY() {
        return (y0 + y1) / 2;
    }
}
