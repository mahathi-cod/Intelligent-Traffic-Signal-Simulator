package com.jayanagar.traffic.model.vehicle;

import com.jayanagar.traffic.model.VehicleType;

public class Bus extends MotorVehicle {

    public Bus() {
        this(0.0);
    }

    public Bus(double initialSpeed) {
        super(VehicleType.BUS, initialSpeed);
    }

    @Override
    public double getLength() {
        return 11.0;
    }

    @Override
    public double getWidth() {
        return 2.5;
    }

    @Override
    public double getHeight() {
        return 3.2;
    }

    @Override
    public double getMaxSpeed() {
        return 9.0;
    }

    @Override
    public double getAcceleration() {
        return 1.2;
    }

    @Override
    public double getDeceleration() {
        return 3.5;
    }
}
