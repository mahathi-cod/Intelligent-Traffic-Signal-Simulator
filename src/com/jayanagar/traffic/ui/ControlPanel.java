package com.jayanagar.traffic.ui;

import com.jayanagar.traffic.exception.SimulationConfigException;
import com.jayanagar.traffic.signal.ControllerMode;
import com.jayanagar.traffic.sim.Simulation;
import com.jayanagar.traffic.sim.SimulationConfig;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ItemEvent;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;

/** Sidebar controls: run/pause/reset, controller strategy, sliders and events. */
public class ControlPanel extends JPanel {
    private final MainFrame frame;
    private final UiKit.FlatButton runButton = new UiKit.FlatButton("Start", Palette.OK);
    private final JComboBox<ControllerMode> modeBox = new JComboBox<>(ControllerMode.values());
    private final JLabel modeHint = UiKit.label(" ", Font.PLAIN, 11, Palette.MUTED);
    private final JSlider speed = new JSlider(1, 16, 3);
    private final JSlider spawn = new JSlider(10, 150, 45);
    private final JSlider green = new JSlider(8, 60, 20);
    private final JLabel speedValue = valueLabel();
    private final JLabel spawnValue = valueLabel();
    private final JLabel greenValue = valueLabel();
    private boolean syncing;

    public ControlPanel(MainFrame frame) {
        this.frame = frame;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBackground(Palette.PANEL);
        setBorder(BorderFactory.createEmptyBorder(4, 18, 4, 18));

        add(left(UiKit.section("Simulation")));
        JPanel runRow = new JPanel(new GridLayout(1, 2, 8, 0));
        runRow.setOpaque(false);
        UiKit.FlatButton reset = new UiKit.FlatButton("Reset", Palette.c(0x64748B));
        runRow.add(runButton);
        runRow.add(reset);
        add(left(runRow));
        runButton.addActionListener(e -> frame.toggleRun());
        reset.addActionListener(e -> frame.resetSimulation());

        add(left(UiKit.section("Signal controller")));
        modeBox.setFont(Palette.font(Font.PLAIN, 13));
        add(left(modeBox));
        add(Box.createVerticalStrut(4));
        add(left(modeHint));
        modeBox.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED && !syncing) {
                ControllerMode m = (ControllerMode) e.getItem();
                frame.getSimulation().setControllerMode(m);
                updateModeHint();
            }
        });

        add(left(UiKit.section("Tuning")));
        add(left(sliderRow("Simulation speed", speed, speedValue, v -> apply(c -> c.setSpeed(v * 0.5)))));
        add(left(sliderRow("Arrival rate", spawn, spawnValue, v -> apply(c -> c.setSpawnPerMinute(v)))));
        add(left(sliderRow("Fixed-time green", green, greenValue, v -> apply(c -> c.setGreenTime(v)))));

        add(left(UiKit.section("Events")));
        JPanel events = new JPanel(new GridLayout(1, 2, 8, 0));
        events.setOpaque(false);
        UiKit.FlatButton ambulance = new UiKit.FlatButton("Ambulance", Palette.DANGER);
        UiKit.FlatButton interlock = new UiKit.FlatButton("Safety test", Palette.ACCENT);
        ambulance.setToolTipText("Dispatch an ambulance: signals ahead of it turn green");
        interlock.setToolTipText("Try an illegal phase change; the interlock must reject it");
        events.add(ambulance);
        events.add(interlock);
        add(left(events));
        ambulance.addActionListener(e -> {
            Simulation s = frame.getSimulation();
            if (!s.isStarted()) {
                s.getLog().warn("Start the simulation before dispatching an ambulance");
            } else {
                s.dispatchAmbulance();
            }
        });
        interlock.addActionListener(e -> frame.getSimulation().runSafetyInterlockTest());

        syncState();
    }

    @FunctionalInterface
    private interface ConfigChange {
        void apply(SimulationConfig config) throws SimulationConfigException;
    }

    private void apply(ConfigChange change) {
        if (syncing) {
            return;
        }
        try {
            change.apply(frame.getSimulation().getConfig());
        } catch (SimulationConfigException ex) {
            frame.getSimulation().getLog().warn("Invalid setting: " + ex.getMessage());
        } finally {
            updateValueLabels();
        }
    }

    private JComponent sliderRow(String title, JSlider slider, JLabel value, IntConsumer onChange) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(UiKit.label(title, Font.PLAIN, 12, Palette.TEXT), BorderLayout.WEST);
        top.add(value, BorderLayout.EAST);
        slider.setOpaque(false);
        slider.setFocusable(false);
        slider.addChangeListener(e -> onChange.accept(slider.getValue()));
        p.add(top, BorderLayout.NORTH);
        p.add(slider, BorderLayout.CENTER);
        p.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        return p;
    }

    private static JLabel valueLabel() {
        JLabel l = new JLabel();
        l.setFont(Palette.font(Font.BOLD, 12));
        l.setForeground(Palette.ACCENT);
        return l;
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        c.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        return c;
    }

    private void updateModeHint() {
        ControllerMode m = frame.getSimulation().getControllerMode();
        modeHint.setText("<html>" + m.getDescription() + "</html>");
        green.setEnabled(m == ControllerMode.FIXED);
    }

    private void updateValueLabels() {
        SimulationConfig c = frame.getSimulation().getConfig();
        speedValue.setText(String.format("%.1fx", c.getSpeed()));
        spawnValue.setText(String.format("%.0f veh/min", c.getSpawnPerMinute()));
        greenValue.setText(String.format("%.0f s", c.getGreenTime()));
    }

    /** Re-reads the simulation state into the widgets (after start/pause/reset). */
    public void syncState() {
        syncing = true;
        try {
            Simulation s = frame.getSimulation();
            SimulationConfig c = s.getConfig();
            speed.setValue((int) Math.round(c.getSpeed() * 2));
            spawn.setValue((int) Math.round(c.getSpawnPerMinute()));
            green.setValue((int) Math.round(c.getGreenTime()));
            modeBox.setSelectedItem(s.getControllerMode());
            boolean running = s.isRunning();
            runButton.setText(running ? "Pause" : s.isStarted() ? "Resume" : "Start");
            runButton.setBase(running ? Palette.WARN : Palette.OK);
        } finally {
            syncing = false;
        }
        updateModeHint();
        updateValueLabels();
    }
}
