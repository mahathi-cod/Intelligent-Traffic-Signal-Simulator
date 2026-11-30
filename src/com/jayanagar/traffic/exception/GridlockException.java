package com.jayanagar.traffic.exception;

/**
 * Unchecked exception raised when traffic cannot move: a lane is backed up to
 * its entry, or a vehicle is stuck inside a junction box.
 */
public class GridlockException extends RuntimeException {

    public GridlockException(String message) {
        super(message);
    }
}
