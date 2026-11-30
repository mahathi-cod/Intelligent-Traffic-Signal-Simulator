package com.jayanagar.traffic.signal;

import com.jayanagar.traffic.model.Axis;
import com.jayanagar.traffic.model.Intersection;

/** A strategy that drives the signal of one junction on its own thread. */
public interface SignalController extends Runnable {

    String getName();

    /** How long the given axis should stay green in the coming cycle (seconds). */
    double computeGreenTime(Axis axis);

    Intersection getIntersection();

    void start();

    void stop();

    int getCycles();
}
