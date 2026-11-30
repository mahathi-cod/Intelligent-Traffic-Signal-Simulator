package com.jayanagar.traffic.model.vehicle;

import com.jayanagar.traffic.model.VehicleType;

public class AutoRickshaw extends MotorVehicle {

    public AutoRickshaw() {
        this(0.0);
    }

    public AutoRickshaw(double initialSpeed) {
        super(VehicleType.AUTO, initialSpeed);
    }

    @Override
    public double getLength() {
        return 2.8;
    }

    @Override
    public double getWidth() {
        return 1.4;
    }

    @Override
    public double getHeight() {
        return 1.7;
    }

    @Override
    public double getMaxSpeed() {
        return 9.5;
    }

    @Override
    public double getAcceleration() {
        return 2.0;
    }
}
