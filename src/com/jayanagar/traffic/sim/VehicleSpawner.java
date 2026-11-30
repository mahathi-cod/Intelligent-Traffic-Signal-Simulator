package com.jayanagar.traffic.sim;

import com.jayanagar.traffic.exception.GridlockException;
import com.jayanagar.traffic.model.Direction;
import com.jayanagar.traffic.model.Lane;
import com.jayanagar.traffic.model.RoadNetwork;
import com.jayanagar.traffic.model.VehicleType;
import com.jayanagar.traffic.model.vehicle.Vehicle;
import com.jayanagar.traffic.model.vehicle.VehicleFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Thread that releases vehicles into the network from the map edges (Poisson arrivals). */
public class VehicleSpawner implements Runnable {
    private static final double ENTRY_SPEED = 8.0;

    private final RoadNetwork network;
    private final SimClock clock;
    private final SimulationConfig config;
    private final Statistics stats;
    private final EventLog log;
    private final Random random = new Random();

    private volatile boolean running = true;
    private Thread thread;

    public VehicleSpawner(RoadNetwork network, SimClock clock, SimulationConfig config,
                          Statistics stats, EventLog log) {
        this.network = network;
        this.clock = clock;
        this.config = config;
        this.stats = stats;
        this.log = log;
    }

    public void start() {
        thread = new Thread(this, "VehicleSpawner");
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
            try {
                thread.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public void run() {
        try {
            while (running) {
                double meanGap = 60.0 / config.getSpawnPerMinute();
                double gap = -Math.log(1 - random.nextDouble()) * meanGap;
                clock.sleep(gap);
                if (running && stats.getActive() < config.getMaxVehicles()) {
                    spawn();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------- overloaded spawning

    /** Spawns a random vehicle at a random entry point. */
    public Vehicle spawn() {
        return spawn(VehicleType.randomRegular(random));
    }

    /** Spawns the given vehicle type at a random entry point. */
    public Vehicle spawn(VehicleType type) {
        List<Lane> entries = network.getEntryLanes();
        return spawn(type, entries.get(random.nextInt(entries.size())));
    }

    /** Spawns the given vehicle type entering the map heading in {@code heading}. */
    public Vehicle spawn(VehicleType type, Direction heading) {
        List<Lane> candidates = new ArrayList<>();
        for (Lane lane : network.getEntryLanes()) {
            if (lane.getHeading() == heading) {
                candidates.add(lane);
            }
        }
        if (candidates.isEmpty()) {
            return spawn(type);
        }
        return spawn(type, candidates.get(random.nextInt(candidates.size())));
    }

    /** Places {@code count} vehicles at random points of the network so the map is not empty at start. */
    public int seed(int count) {
        List<Lane> lanes = network.getLanes();
        int placed = 0;
        for (int attempt = 0; attempt < count * 4 && placed < count; attempt++) {
            Lane lane = lanes.get(random.nextInt(lanes.size()));
            VehicleType type = VehicleType.randomRegular(random);
            Vehicle v = VehicleFactory.create(type, 6 + random.nextDouble() * 4);
            double min = v.getLength() + (lane.getFrom() != null ? RoadNetwork.ROAD_HALF + 2 : 0);
            double max = lane.getStopLinePos() - 4;
            double pos = min + random.nextDouble() * Math.max(1, max - min);
            if (lane.insert(v, pos, lane.chooseNext(random))) {
                stats.recordSpawn(type);
                placed++;
            }
        }
        return placed;
    }

    private Vehicle spawn(VehicleType type, Lane entry) {
        Vehicle v = VehicleFactory.create(type, ENTRY_SPEED);
        try {
            if (!entry.hasRoomFor(v.getLength())) {
                throw new GridlockException(entry.describe() + " entry is backed up; " + v.describe() + " could not enter");
            }
            entry.accept(v, 0, v.hasPriority() ? entry.chooseClearest() : entry.chooseNext(random));
            stats.recordSpawn(type);
            if (v.hasPriority()) {
                log.warn(v.describe() + " dispatched via " + entry.describe());
            }
            return v;
        } catch (GridlockException e) {
            stats.recordBlockedEntry();
            if (v.hasPriority()) {
                log.warn(e.getMessage());
            }
            return null;
        }
    }
}
