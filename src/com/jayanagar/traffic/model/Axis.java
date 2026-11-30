package com.jayanagar.traffic.model;

/** The two conflicting movements at a 4-way junction. */
public enum Axis {
    NS("North-South"),
    EW("East-West");

    private final String label;

    Axis(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public Axis other() {
        return this == NS ? EW : NS;
    }
}
