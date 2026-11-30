package com.jayanagar.traffic.sim;

import com.jayanagar.traffic.exception.SimulationConfigException;

/**
 * Tunable settings. Fields are volatile because the UI/console thread writes
 * them while simulation threads read them. Setters validate and throw a
 * checked {@link SimulationConfigException} for bad values.
 */
public class SimulationConfig {
    private volatile double greenTime = 20;
    private volatile double yellowTime = 3;
    private volatile double allRedTime = 2;
    private volatile double minGreen = 8;
    private volatile double maxGreen = 45;
    private volatile double spawnPerMinute = 45;
    private volatile double speed = 1.5;
    private volatile int maxVehicles = 260;

    public SimulationConfig() {
    }

    /** Copy constructor (used when the simulation is reset). */
    public SimulationConfig(SimulationConfig other) {
        this.greenTime = other.greenTime;
        this.yellowTime = other.yellowTime;
        this.allRedTime = other.allRedTime;
        this.minGreen = other.minGreen;
        this.maxGreen = other.maxGreen;
        this.spawnPerMinute = other.spawnPerMinute;
        this.speed = other.speed;
        this.maxVehicles = other.maxVehicles;
    }

    // ------------------------------------------------ overloaded setters

    public void setGreenTime(double seconds) throws SimulationConfigException {
        if (seconds < 8 || seconds > 90) {
            throw new SimulationConfigException("Green time must be between 8 and 90 seconds (got " + seconds + ")");
        }
        this.greenTime = seconds;
    }

    public void setGreenTime(String text) throws SimulationConfigException {
        setGreenTime(parse(text, "green time"));
    }

    public void setSpawnPerMinute(double perMinute) throws SimulationConfigException {
        if (perMinute < 5 || perMinute > 200) {
            throw new SimulationConfigException("Arrival rate must be 5-200 vehicles/min (got " + perMinute + ")");
        }
        this.spawnPerMinute = perMinute;
    }

    public void setSpawnPerMinute(String text) throws SimulationConfigException {
        setSpawnPerMinute(parse(text, "arrival rate"));
    }

    public void setSpeed(double multiplier) throws SimulationConfigException {
        if (multiplier < 0.25 || multiplier > 10) {
            throw new SimulationConfigException("Speed must be between 0.25x and 10x (got " + multiplier + ")");
        }
        this.speed = multiplier;
    }

    public void setSpeed(String text) throws SimulationConfigException {
        setSpeed(parse(text, "speed"));
    }

    private static double parse(String text, String what) throws SimulationConfigException {
        if (text == null || text.isBlank()) {
            throw new SimulationConfigException("Please enter a value for " + what);
        }
        try {
            return Double.parseDouble(text.trim().replace("x", ""));
        } catch (NumberFormatException e) {
            throw new SimulationConfigException("'" + text.trim() + "' is not a valid number for " + what, e);
        }
    }

    // ------------------------------------------------------------ getters

    public double getGreenTime() {
        return greenTime;
    }

    public double getYellowTime() {
        return yellowTime;
    }

    public double getAllRedTime() {
        return allRedTime;
    }

    public double getMinGreen() {
        return minGreen;
    }

    public double getMaxGreen() {
        return maxGreen;
    }

    public double getSpawnPerMinute() {
        return spawnPerMinute;
    }

    public double getSpeed() {
        return speed;
    }

    public int getMaxVehicles() {
        return maxVehicles;
    }
}
