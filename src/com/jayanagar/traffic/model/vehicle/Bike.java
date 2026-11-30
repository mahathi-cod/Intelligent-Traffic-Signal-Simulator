package com.jayanagar.traffic.model.vehicle;

import com.jayanagar.traffic.model.VehicleType;

public class Bike extends MotorVehicle {

    public Bike() {
        this(0.0);
    }

    public Bike(double initialSpeed) {
        super(VehicleType.BIKE, initialSpeed);
    }

    @Override
    public double getLength() {
        return 2.0;
    }

    @Override
    public double getWidth() {
        return 0.8;
    }

    @Override
    public double getHeight() {
        return 1.5;
    }

    @Override
    public double getMaxSpeed() {
        return 13.0;
    }

    @Override
    public double getAcceleration() {
        return 3.5;
    }

    @Override
    public double getDeceleration() {
        return 5.0;
    }
}
