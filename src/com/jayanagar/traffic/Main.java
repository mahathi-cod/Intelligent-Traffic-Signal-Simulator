package com.jayanagar.traffic;

import com.jayanagar.traffic.console.ConsoleApp;
import com.jayanagar.traffic.sim.Simulation;
import com.jayanagar.traffic.ui.MainFrame;

import java.awt.GraphicsEnvironment;
import javax.swing.SwingUtilities;

/**
 * Entry point.
 *   java -jar TrafficSimulator.jar            -> Swing GUI (bird's-eye 3D + map)
 *   java -jar TrafficSimulator.jar --console  -> menu-driven console version
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        boolean console = GraphicsEnvironment.isHeadless();
        boolean autostart = false;
        boolean mapFirst = false;
        for (String arg : args) {
            if (arg.equalsIgnoreCase("--console") || arg.equalsIgnoreCase("-c")) {
                console = true;
            } else if (arg.equalsIgnoreCase("--autostart")) {
                autostart = true;
            } else if (arg.equalsIgnoreCase("--map")) {
                mapFirst = true;
            }
        }
        if (console) {
            new ConsoleApp(new Simulation()).run();
        } else {
            final boolean start = autostart;
            final boolean map = mapFirst;
            SwingUtilities.invokeLater(() -> {
                MainFrame.installLookAndFeel();
                MainFrame frame = new MainFrame();
                frame.setVisible(true);
                if (map) {
                    frame.showView("map");
                }
                if (start) {
                    frame.toggleRun();
                }
            });
        }
    }
}
