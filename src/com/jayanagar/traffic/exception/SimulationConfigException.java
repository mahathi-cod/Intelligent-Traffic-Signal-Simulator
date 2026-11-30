package com.jayanagar.traffic.exception;

/** Checked exception for invalid user-supplied simulation settings. */
public class SimulationConfigException extends Exception {

    public SimulationConfigException(String message) {
        super(message);
    }

    public SimulationConfigException(String message, Throwable cause) {
        super(message, cause);
    }
}
