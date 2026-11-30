package com.jayanagar.traffic.model.vehicle;

import com.jayanagar.traffic.model.VehicleType;

/** Creates the right {@link Vehicle} subclass for a {@link VehicleType}. */
public final class VehicleFactory {

    private VehicleFactory() {
    }

    public static Vehicle create(VehicleType type) {
        return create(type, 0.0);
    }

    public static Vehicle create(VehicleType type, double initialSpeed) {
        return switch (type) {
            case CAR -> new Car(initialSpeed);
            case BUS -> new Bus(initialSpeed);
            case AUTO -> new AutoRickshaw(initialSpeed);
            case BIKE -> new Bike(initialSpeed);
            case AMBULANCE -> new EmergencyVehicle(initialSpeed);
        };
    }
}
