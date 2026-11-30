package com.jayanagar.traffic.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Dark title bar with the view switcher (Bird's-eye 3D / Map) and a run-state badge. */
public class HeaderBar extends JPanel {
    private final StatusBadge badge = new StatusBadge();
    private final UiKit.PillToggle iso = new UiKit.PillToggle("Bird's-eye 3D");
    private final UiKit.PillToggle map = new UiKit.PillToggle("Map");

    public HeaderBar(Consumer<String> onViewChange) {
        super(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));
        setPreferredSize(new Dimension(100, 68));

        JPanel titles = new JPanel(new GridLayout(2, 1));
        titles.setOpaque(false);
        titles.add(UiKit.label("Intelligent Traffic Signal Simulator", Font.BOLD, 19, Color.WHITE));
        titles.add(UiKit.label("Jayanagar 4th Block, Bengaluru  ·  9 four-way junctions  ·  left-hand traffic",
                Font.PLAIN, 12, new Color(185, 196, 222)));
        add(titles, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        right.setOpaque(false);
        map.setPreferredSize(new Dimension(90, 32));
        ButtonGroup group = new ButtonGroup();
        group.add(iso);
        group.add(map);
        iso.setSelected(true);
        iso.addActionListener(e -> onViewChange.accept("iso"));
        map.addActionListener(e -> onViewChange.accept("map"));
        right.add(badge);
        right.add(iso);
        right.add(map);
        add(right, BorderLayout.EAST);
    }

    void select(String view) {
        ("map".equals(view) ? map : iso).setSelected(true);
    }

    public void setRunning(boolean running, boolean started) {
        badge.set(running ? "RUNNING" : started ? "PAUSED" : "READY",
                running ? Palette.OK : started ? Palette.WARN : new Color(140, 152, 180));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0;
        g.setPaint(new GradientPaint(0, 0, Palette.HEADER_A, getWidth(), 0, Palette.HEADER_B));
        g.fillRect(0, 0, getWidth(), getHeight());
    }

    private static final class StatusBadge extends JComponent {
        private String text = "READY";
        private Color color = Color.GRAY;

        StatusBadge() {
            setPreferredSize(new Dimension(104, 32));
            setFont(Palette.font(Font.BOLD, 12));
        }

        void set(String text, Color color) {
            if (!text.equals(this.text) || !color.equals(this.color)) {
                this.text = text;
                this.color = color;
                repaint();
            }
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(new Color(255, 255, 255, 22));
            g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), getHeight(), getHeight()));
            g.setColor(color);
            g.fill(new Ellipse2D.Double(14, getHeight() / 2.0 - 5, 10, 10));
            g.setColor(Color.WHITE);
            g.setFont(getFont());
            g.drawString(text, 32, getHeight() / 2 + g.getFontMetrics().getAscent() / 2 - 2);
            g.dispose();
        }
    }
}
