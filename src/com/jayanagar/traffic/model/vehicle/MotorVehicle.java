package com.jayanagar.traffic.model.vehicle;

import com.jayanagar.traffic.model.VehicleType;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Second level of the hierarchy: a registered motor vehicle.
 * KA-05 is the Jayanagar RTO code.
 */
public abstract class MotorVehicle extends Vehicle {
    private static final String SERIES = "ABCDEFGHJKLMNPRSTUVWXYZ";

    protected final String registration;

    protected MotorVehicle(VehicleType type, double initialSpeed) {
        super(type, initialSpeed);
        this.registration = makeRegistration();
    }

    protected MotorVehicle(VehicleType type) {
        this(type, 0.0);
    }

    private static String makeRegistration() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return String.format("KA-05-%c%c-%04d",
                SERIES.charAt(r.nextInt(SERIES.length())),
                SERIES.charAt(r.nextInt(SERIES.length())),
                r.nextInt(1, 10000));
    }

    public String getRegistration() {
        return registration;
    }

    @Override
    public String describe() {
        return super.describe() + " [" + registration + "]";
    }
}
