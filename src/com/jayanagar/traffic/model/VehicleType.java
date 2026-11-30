package com.jayanagar.traffic.model;

import java.util.Random;

/** Kinds of vehicles seen on Jayanagar roads, with their relative spawn weights. */
public enum VehicleType {
    CAR("Car", 48),
    BUS("BMTC Bus", 7),
    AUTO("Auto-rickshaw", 23),
    BIKE("Two-wheeler", 22),
    AMBULANCE("Ambulance", 0);

    private final String label;
    private final int spawnWeight;

    VehicleType(String label, int spawnWeight) {
        this.label = label;
        this.spawnWeight = spawnWeight;
    }

    public String getLabel() {
        return label;
    }

    public int getSpawnWeight() {
        return spawnWeight;
    }

    /** Picks a regular (non-emergency) vehicle type using the spawn weights. */
    public static VehicleType randomRegular(Random random) {
        int total = 0;
        for (VehicleType t : values()) {
            total += t.spawnWeight;
        }
        int k = random.nextInt(total);
        for (VehicleType t : values()) {
            k -= t.spawnWeight;
            if (k < 0) {
                return t;
            }
        }
        return CAR;
    }
}
