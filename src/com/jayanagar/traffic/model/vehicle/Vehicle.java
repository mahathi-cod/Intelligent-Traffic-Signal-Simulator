package com.jayanagar.traffic.model.vehicle;

import com.jayanagar.traffic.model.Lane;
import com.jayanagar.traffic.model.VehicleType;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Base class of every road user. Subclasses define their size and
 * performance by overriding the abstract getters (runtime polymorphism):
 * the engine moves a {@code Vehicle} without knowing its concrete type.
 */
public abstract class Vehicle {
    private static int nextId = 1;

    protected final int id;
    protected final VehicleType type;
    protected final double speedFactor;
    protected final int colorIndex;

    protected Lane lane;
    protected Lane nextLane;
    protected Lane prevLane;
    protected double pos;
    protected double speed;
    protected double waitTime;
    protected double travelTime;
    protected double stoppedFor;
    protected boolean committed;
    private long lastStep = -1;

    protected Vehicle(VehicleType type, double initialSpeed) {
        this.id = allocateId();
        this.type = type;
        this.speed = Math.max(0, initialSpeed);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        this.speedFactor = 0.85 + r.nextDouble() * 0.25;
        this.colorIndex = r.nextInt(1000);
    }

    protected Vehicle(VehicleType type) {
        this(type, 0.0);
    }

    private static synchronized int allocateId() {
        return nextId++;
    }

    /** Total vehicles ever created in this JVM (a static, class-level counter). */
    public static synchronized int getTotalCreated() {
        return nextId - 1;
    }

    // ------------------------------------------------- polymorphic behaviour

    public abstract double getLength();

    public abstract double getWidth();

    public abstract double getHeight();

    public abstract double getMaxSpeed();

    public double getAcceleration() {
        return 2.5;
    }

    public double getDeceleration() {
        return 4.5;
    }

    /** Emergency vehicles override this to request green and ignore red lights. */
    public boolean hasPriority() {
        return false;
    }

    public String describe() {
        return type.getLabel() + " #" + id;
    }

    // ------------------------------------------------------------- movement

    public void placeOn(Lane lane, double pos, Lane next) {
        this.prevLane = this.lane;
        this.lane = lane;
        this.pos = pos;
        this.nextLane = next;
        this.committed = false;
    }

    /**
     * Moves the vehicle forward for {@code dt} seconds without running into an
     * obstacle {@code obstacle} metres ahead (a stop line or the car in front).
     */
    public void advance(double dt, double obstacle) {
        double room = Math.max(0, obstacle);
        double vmax = getMaxSpeed() * speedFactor;
        double safe = Math.sqrt(2 * getDeceleration() * room);
        double target = Math.min(vmax, safe);
        if (speed < target) {
            speed = Math.min(target, speed + getAcceleration() * dt);
        } else {
            speed = target;
        }
        double step = speed * dt;
        if (step > room) {
            step = room;
            speed = Math.min(speed, room / dt);
        }
        pos += step;
        travelTime += dt;
        if (speed < 0.8) {
            waitTime += dt;
            stoppedFor += dt;
        } else {
            stoppedFor = 0;
        }
    }

    /** Ensures a vehicle is updated only once per engine step. */
    public boolean markStep(long step) {
        if (lastStep == step) {
            return false;
        }
        lastStep = step;
        return true;
    }

    // ------------------------------------------------------------- getters

    public int getId() {
        return id;
    }

    public VehicleType getType() {
        return type;
    }

    public int getColorIndex() {
        return colorIndex;
    }

    public Lane getLane() {
        return lane;
    }

    public Lane getNextLane() {
        return nextLane;
    }

    public Lane getPrevLane() {
        return prevLane;
    }

    public double getPos() {
        return pos;
    }

    public double getSpeed() {
        return speed;
    }

    public double getWaitTime() {
        return waitTime;
    }

    public double getTravelTime() {
        return travelTime;
    }

    public double getStoppedFor() {
        return stoppedFor;
    }

    public boolean isCommitted() {
        return committed;
    }

    public void setCommitted(boolean committed) {
        this.committed = committed;
    }

    @Override
    public String toString() {
        return describe();
    }
}
