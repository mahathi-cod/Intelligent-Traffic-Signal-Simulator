package com.jayanagar.traffic.console;

import com.jayanagar.traffic.exception.SimulationConfigException;
import com.jayanagar.traffic.model.Axis;
import com.jayanagar.traffic.model.Intersection;
import com.jayanagar.traffic.model.RoadNetwork;
import com.jayanagar.traffic.signal.ControllerMode;
import com.jayanagar.traffic.signal.TrafficSignal;
import com.jayanagar.traffic.signal.TrafficSignal.Phase;
import com.jayanagar.traffic.sim.SimClock;
import com.jayanagar.traffic.sim.Simulation;
import com.jayanagar.traffic.sim.Statistics;

import java.util.List;
import java.util.Scanner;

/** Menu-driven console version of the simulator (the mandatory console interface). */
public class ConsoleApp {

    @FunctionalInterface
    private interface ConfigSetter {
        void apply(String value) throws SimulationConfigException;
    }

    private final Simulation sim;
    private final Scanner in = new Scanner(System.in);

    public ConsoleApp(Simulation sim) {
        this.sim = sim;
    }

    public void run() {
        printBanner();
        try {
            boolean exit = false;
            while (!exit) {
                printMenu();
                String choice = readLine("Choose an option");
                if (choice == null) {
                    break;
                }
                exit = handle(choice.trim());
            }
        } finally {
            sim.shutdown();
            System.out.println();
            System.out.println("Simulation stopped and all threads shut down. Goodbye!");
        }
    }

    private boolean handle(String choice) {
        switch (choice) {
            case "1" -> {
                sim.start();
                say("Simulation running with " + sim.getControllerMode().getLabel() + " signal control.");
            }
            case "2" -> {
                sim.pause();
                say("Paused at " + SimClock.format(sim.getClock().now()) + ".");
            }
            case "3" -> printStatus();
            case "4" -> watchLive();
            case "5" -> monitorJunction();
            case "6" -> configure("New fixed green time in seconds (8-90)", v -> sim.getConfig().setGreenTime(v));
            case "7" -> configure("New arrival rate in vehicles/min (5-200)", v -> sim.getConfig().setSpawnPerMinute(v));
            case "8" -> configure("New simulation speed, e.g. 2 for 2x (0.25-10)", v -> sim.getConfig().setSpeed(v));
            case "9" -> switchController();
            case "10" -> {
                if (!sim.isStarted()) {
                    say("Start the simulation first (option 1).");
                } else if (sim.dispatchAmbulance() != null) {
                    say("Ambulance dispatched. Signals ahead of it will turn green.");
                }
            }
            case "11" -> say(sim.runSafetyInterlockTest());
            case "12" -> {
                System.out.println();
                System.out.println("  ---- Statistics ----");
                System.out.print(sim.getStats().summary(sim.getClock().now()));
            }
            case "13" -> {
                System.out.println();
                List<String> lines = sim.getLog().recent(20);
                if (lines.isEmpty()) {
                    say("No events yet.");
                }
                for (String line : lines) {
                    System.out.println("  " + line);
                }
            }
            case "0" -> {
                return true;
            }
            default -> say("Unknown option '" + choice + "'.");
        }
        return false;
    }

    // ----------------------------------------------------------- features

    private void printStatus() {
        double now = sim.getClock().now();
        Statistics st = sim.getStats();
        System.out.println();
        System.out.printf("  Sim time %s | %s | %s control | %d vehicles on road | throughput %d veh/min%n",
                SimClock.format(now), sim.isRunning() ? "RUNNING" : "PAUSED", sim.getControllerMode().getLabel(),
                st.getActive(), st.getThroughputPerMinute(now));
        System.out.println("  ---------------------------------------------------------------------------");
        System.out.println("  ID   Junction                  Phase       Left  NS-queue EW-queue Crossed");
        System.out.println("  ---------------------------------------------------------------------------");
        for (Intersection j : sim.getNetwork().getIntersections()) {
            TrafficSignal s = j.getSignal();
            System.out.printf("  %-4s %-25s %-10s %4.0fs %8d %8d %7d%n",
                    j.getCode(), j.getName(), s.getPhase().label(), s.remaining(now),
                    j.queue(Axis.NS), j.queue(Axis.EW), st.getCrossings(j.getId()));
        }
        printSignalGrid();
    }

    private void printSignalGrid() {
        System.out.println();
        System.out.println("  Signal map  (N = North-South green, E = East-West green, n/e = amber, R = all red)");
        System.out.printf("  %-12s", "");
        for (String main : RoadNetwork.MAINS) {
            System.out.printf("%-14s", "   " + main);
        }
        System.out.println();
        for (int r = 0; r < 3; r++) {
            System.out.printf("  %-12s", "");
            for (int c = 0; c < 3; c++) {
                System.out.printf("%-14s", "      |");
            }
            System.out.println();
            System.out.printf("  %-12s", RoadNetwork.CROSSES[r]);
            for (int c = 0; c < 3; c++) {
                Intersection j = sim.getNetwork().getIntersection(r, c);
                System.out.printf("%-14s", "----[" + j.getSignal().getPhase().symbol() + "]-----");
            }
            System.out.println();
        }
        System.out.printf("  %-12s", "");
        for (int c = 0; c < 3; c++) {
            System.out.printf("%-14s", "      |");
        }
        System.out.println();
    }

    private void watchLive() {
        if (!sim.isRunning()) {
            say("The simulation is not running. Choose option 1 first.");
            return;
        }
        int seconds = readInt("Watch for how many seconds (1-60)", 10, 1, 60);
        System.out.println();
        System.out.println("  time      active  out/min  avg-wait  junction phases J1..J9");
        try {
            for (int i = 0; i < seconds; i++) {
                double now = sim.getClock().now();
                Statistics st = sim.getStats();
                StringBuilder phases = new StringBuilder();
                for (Intersection j : sim.getNetwork().getIntersections()) {
                    phases.append(j.getSignal().getPhase().symbol()).append(' ');
                }
                System.out.printf("  %s %6d %8d %8.1fs  %s%n", SimClock.format(now), st.getActive(),
                        st.getThroughputPerMinute(now), st.getAverageWait(), phases);
                Thread.sleep(1000);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Uses wait()/notifyAll() on the signal to print every phase change of one junction. */
    private void monitorJunction() {
        if (!sim.isRunning()) {
            say("The simulation is not running. Choose option 1 first.");
            return;
        }
        int id = readInt("Junction number (1-9)", 5, 1, 9);
        int seconds = readInt("Monitor for how many seconds (5-120)", 30, 5, 120);
        Intersection j = sim.getNetwork().getIntersections().get(id - 1);
        TrafficSignal signal = j.getSignal();
        System.out.println("  Waiting on " + j.getCode() + " (" + j.getName() + ") for phase changes...");
        long end = System.currentTimeMillis() + seconds * 1000L;
        Phase known = signal.getPhase();
        try {
            while (System.currentTimeMillis() < end) {
                Phase now = signal.awaitChange(known, end - System.currentTimeMillis());
                if (now != known) {
                    System.out.printf("  [%s] %s: %-10s -> %-10s (planned %.0fs, NS queue %d, EW queue %d)%n",
                            SimClock.format(sim.getClock().now()), j.getCode(), known.label(), now.label(),
                            signal.getPlannedDuration(), j.queue(Axis.NS), j.queue(Axis.EW));
                    known = now;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            System.out.println("  Monitoring of " + j.getCode() + " finished.");
        }
    }

    private void switchController() {
        System.out.println("  1. " + ControllerMode.FIXED.getLabel() + "  - " + ControllerMode.FIXED.getDescription());
        System.out.println("  2. " + ControllerMode.ADAPTIVE.getLabel() + "    - " + ControllerMode.ADAPTIVE.getDescription());
        int pick = readInt("Controller", 2, 1, 2);
        sim.setControllerMode(pick == 1 ? ControllerMode.FIXED : ControllerMode.ADAPTIVE);
        say("Now using " + sim.getControllerMode().getLabel() + " control at all 9 junctions.");
    }

    private void configure(String prompt, ConfigSetter setter) {
        String value = readLine(prompt);
        if (value == null) {
            return;
        }
        try {
            setter.apply(value);
            say("Updated.");
        } catch (SimulationConfigException e) {
            say("Invalid input: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------- helpers

    private void printBanner() {
        System.out.println("==============================================================");
        System.out.println("   INTELLIGENT TRAFFIC SIGNAL SIMULATOR  (4-way junctions)");
        System.out.println("   Jayanagar 4th Block, Bengaluru  -  console edition");
        System.out.println("==============================================================");
        System.out.println("   3 Mains x 3 Crosses = 9 signalised junctions, left-hand traffic.");
        System.out.println("   Each junction's signal runs on its own thread.");
    }

    private void printMenu() {
        System.out.println();
        System.out.println("  ---------------------- MENU ----------------------");
        System.out.println("   1. Start / resume simulation     8. Set simulation speed");
        System.out.println("   2. Pause simulation              9. Switch controller (Fixed/Adaptive)");
        System.out.println("   3. Show junction status         10. Dispatch ambulance");
        System.out.println("   4. Watch live                   11. Safety-interlock test");
        System.out.println("   5. Monitor one junction         12. Statistics");
        System.out.println("   6. Set fixed green time         13. Recent event log");
        System.out.println("   7. Set arrival rate              0. Exit");
    }

    private String readLine(String prompt) {
        System.out.print("  " + prompt + " > ");
        System.out.flush();
        if (!in.hasNextLine()) {
            return null;
        }
        return in.nextLine();
    }

    private int readInt(String prompt, int fallback, int min, int max) {
        String text = readLine(prompt + " [" + fallback + "]");
        if (text == null || text.isBlank()) {
            return fallback;
        }
        try {
            int value = Integer.parseInt(text.trim());
            if (value < min || value > max) {
                say("Out of range, using " + fallback + ".");
                return fallback;
            }
            return value;
        } catch (NumberFormatException e) {
            say("'" + text.trim() + "' is not a number, using " + fallback + ".");
            return fallback;
        }
    }

    private static void say(String message) {
        System.out.println("  >> " + message);
    }
}
