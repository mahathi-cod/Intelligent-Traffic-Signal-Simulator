package com.jayanagar.traffic.ui;

import com.jayanagar.traffic.signal.ControllerMode;
import com.jayanagar.traffic.sim.Simulation;
import com.jayanagar.traffic.sim.SimulationConfig;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.WindowConstants;

/** Main window: header, the two views (card layout) and the sidebar. */
public class MainFrame extends JFrame {
    private Simulation sim;
    private final IsometricView isoView;
    private final MapView mapView;
    private final ControlPanel controls;
    private final StatsPanel statsPanel;
    private final HeaderBar header;
    private final CardLayout cards = new CardLayout();
    private final JPanel center = new JPanel(cards);
    private final Consumer<String> logListener;
    private volatile String activeView = "iso";

    public MainFrame() {
        super("Intelligent Traffic Signal Simulator - Jayanagar 4th Block");
        sim = new Simulation();
        CityScenery scenery = new CityScenery(sim.getNetwork());
        isoView = new IsometricView(sim, scenery);
        mapView = new MapView(sim, scenery);
        center.add(isoView, "iso");
        center.add(mapView, "map");

        header = new HeaderBar(this::showView);
        statsPanel = new StatsPanel(sim);
        controls = new ControlPanel(this);

        JPanel side = new JPanel(new BorderLayout());
        side.setBackground(Palette.PANEL);
        side.add(controls, BorderLayout.NORTH);
        side.add(statsPanel, BorderLayout.CENTER);
        JScrollPane sideScroll = new JScrollPane(side);
        sideScroll.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, Palette.BORDER));
        sideScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sideScroll.getVerticalScrollBar().setUnitIncrement(16);
        sideScroll.setPreferredSize(new Dimension(390, 100));

        setLayout(new BorderLayout());
        add(header, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(sideScroll, BorderLayout.EAST);

        logListener = line -> SwingUtilities.invokeLater(() -> statsPanel.appendLog(line));
        sim.getLog().addListener(logListener);

        new Timer(33, e -> {
            if ("iso".equals(activeView)) {
                isoView.repaint();
            } else {
                mapView.repaint();
            }
            header.setRunning(sim.isRunning(), sim.isStarted());
        }).start();
        new Timer(400, e -> statsPanel.refresh()).start();

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                sim.shutdown();
                System.exit(0);
            }
        });
        Dimension screen = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(1500, (int) (screen.width * 0.92)), Math.min(920, (int) (screen.height * 0.88)));
        setMinimumSize(new Dimension(1000, 640));
        setLocationRelativeTo(null);
        setExtendedState(MAXIMIZED_BOTH);
        sim.getLog().info("Welcome! Press Start to begin. Adaptive control is selected.");
    }

    public static void installLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // fall back to the default look and feel
        }
    }

    public Simulation getSimulation() {
        return sim;
    }

    public void toggleRun() {
        if (sim.isRunning()) {
            sim.pause();
        } else {
            sim.start();
        }
        controls.syncState();
    }

    /** Stops every thread of the current simulation and starts a fresh one with the same settings. */
    public void resetSimulation() {
        ControllerMode mode = sim.getControllerMode();
        SimulationConfig config = new SimulationConfig(sim.getConfig());
        sim.getLog().removeListener(logListener);
        sim.shutdown();
        sim = new Simulation(config);
        sim.setControllerMode(mode);
        sim.getLog().addListener(logListener);
        isoView.setSimulation(sim);
        mapView.setSimulation(sim);
        statsPanel.setSimulation(sim);
        statsPanel.clearLog();
        controls.syncState();
        sim.getLog().info("Simulation reset (" + mode.getLabel() + " control). Press Start to run.");
    }

    /** Shows "iso" (bird's-eye) or "map". */
    public void showView(String name) {
        header.select(name);
        activeView = name;
        cards.show(center, name);
    }
}
