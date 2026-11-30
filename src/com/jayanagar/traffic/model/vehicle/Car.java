package com.jayanagar.traffic.model.vehicle;

import com.jayanagar.traffic.model.VehicleType;

public class Car extends MotorVehicle {

    public Car() {
        this(0.0);
    }

    public Car(double initialSpeed) {
        super(VehicleType.CAR, initialSpeed);
    }

    @Override
    public double getLength() {
        return 4.4;
    }

    @Override
    public double getWidth() {
        return 1.9;
    }

    @Override
    public double getHeight() {
        return 1.5;
    }

    @Override
    public double getMaxSpeed() {
        return 12.0;
    }
}
