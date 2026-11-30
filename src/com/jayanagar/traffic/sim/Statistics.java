package com.jayanagar.traffic.sim;

import com.jayanagar.traffic.model.VehicleType;
import com.jayanagar.traffic.model.vehicle.Vehicle;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Map;

/** Running totals, updated from several threads, so every method is synchronized. */
public class Statistics {
    private int spawned;
    private int exited;
    private int towed;
    private int blockedEntries;
    private int ambulances;
    private int safetyBlocks;
    private int phaseChanges;
    private double totalWait;
    private double totalTravel;
    private int ambulanceTrips;
    private double ambulanceTravel;
    private double ambulanceWait;
    private final int[] crossings;
    private final Map<VehicleType, Integer> spawnedByType = new EnumMap<>(VehicleType.class);
    private final Deque<Double> recentExits = new ArrayDeque<>();

    public Statistics(int junctionCount) {
        this.crossings = new int[junctionCount];
    }

    public synchronized void recordSpawn(VehicleType type) {
        spawned++;
        spawnedByType.merge(type, 1, Integer::sum);
        if (type == VehicleType.AMBULANCE) {
            ambulances++;
        }
    }

    public synchronized void recordExit(Vehicle v, double now) {
        if (v.hasPriority()) {
            ambulanceTrips++;
            ambulanceTravel += v.getTravelTime();
            ambulanceWait += v.getWaitTime();
        }
        exited++;
        totalWait += v.getWaitTime();
        totalTravel += v.getTravelTime();
        recentExits.addLast(now);
        trim(now);
    }

    public synchronized void recordTowed() {
        towed++;
    }

    public synchronized void recordBlockedEntry() {
        blockedEntries++;
    }

    public synchronized void recordSafetyBlock() {
        safetyBlocks++;
    }

    public synchronized void recordPhaseChange() {
        phaseChanges++;
    }

    public synchronized void recordCrossing(int junctionId) {
        crossings[junctionId]++;
    }

    private void trim(double now) {
        while (!recentExits.isEmpty() && recentExits.peekFirst() < now - 60) {
            recentExits.removeFirst();
        }
    }

    public synchronized int getThroughputPerMinute(double now) {
        trim(now);
        return recentExits.size();
    }

    public synchronized int getActive() {
        return spawned - exited - towed;
    }

    public synchronized double getAverageWait() {
        return exited == 0 ? 0 : totalWait / exited;
    }

    public synchronized double getAverageTravel() {
        return exited == 0 ? 0 : totalTravel / exited;
    }

    public synchronized int getSpawned() {
        return spawned;
    }

    public synchronized int getExited() {
        return exited;
    }

    public synchronized int getTowed() {
        return towed;
    }

    public synchronized int getBlockedEntries() {
        return blockedEntries;
    }

    public synchronized int getAmbulances() {
        return ambulances;
    }

    public synchronized int getSafetyBlocks() {
        return safetyBlocks;
    }

    public synchronized int getPhaseChanges() {
        return phaseChanges;
    }

    public synchronized int getCrossings(int junctionId) {
        return crossings[junctionId];
    }

    public synchronized String summary(double now) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("  Simulated time       : %s%n", SimClock.format(now)));
        sb.append(String.format("  Vehicles spawned     : %d%n", spawned));
        for (Map.Entry<VehicleType, Integer> e : spawnedByType.entrySet()) {
            sb.append(String.format("      %-16s : %d%n", e.getKey().getLabel(), e.getValue()));
        }
        sb.append(String.format("  Vehicles on road     : %d%n", spawned - exited - towed));
        sb.append(String.format("  Vehicles exited      : %d%n", exited));
        sb.append(String.format("  Throughput           : %d veh/min (last 60 s)%n", getThroughputPerMinute(now)));
        sb.append(String.format("  Average wait         : %.1f s per vehicle%n", getAverageWait()));
        sb.append(String.format("  Average trip time    : %.1f s%n", getAverageTravel()));
        sb.append(String.format("  Ambulances dispatched: %d%n", ambulances));
        if (ambulanceTrips > 0) {
            sb.append(String.format("  Ambulance avg trip   : %.1f s (avg %.1f s stopped)%n",
                    ambulanceTravel / ambulanceTrips, ambulanceWait / ambulanceTrips));
        }
        sb.append(String.format("  Signal phase changes : %d%n", phaseChanges));
        sb.append(String.format("  Interlock blocks     : %d%n", safetyBlocks));
        sb.append(String.format("  Entries blocked      : %d%n", blockedEntries));
        sb.append(String.format("  Vehicles towed       : %d%n", towed));
        return sb.toString();
    }
}
