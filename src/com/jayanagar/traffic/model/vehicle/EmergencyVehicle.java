package com.jayanagar.traffic.model.vehicle;

import com.jayanagar.traffic.model.VehicleType;

/** An ambulance: requests green from every signal it approaches and may cross on red. */
public class EmergencyVehicle extends MotorVehicle {

    public EmergencyVehicle() {
        this(0.0);
    }

    public EmergencyVehicle(double initialSpeed) {
        super(VehicleType.AMBULANCE, initialSpeed);
    }

    @Override
    public double getLength() {
        return 5.5;
    }

    @Override
    public double getWidth() {
        return 2.1;
    }

    @Override
    public double getHeight() {
        return 2.4;
    }

    @Override
    public double getMaxSpeed() {
        return 17.0;
    }

    @Override
    public double getAcceleration() {
        return 4.0;
    }

    @Override
    public boolean hasPriority() {
        return true;
    }

    @Override
    public String describe() {
        return "AMBULANCE #" + id + " [" + registration + "]";
    }
}
