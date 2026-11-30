package com.jayanagar.traffic.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;

/** Small custom-painted Swing widgets used by the sidebar and header. */
public final class UiKit {
    private UiKit() {
    }

    public static JLabel section(String text) {
        JLabel l = new JLabel(text.toUpperCase());
        l.setFont(Palette.font(Font.BOLD, 11));
        l.setForeground(Palette.MUTED);
        l.setBorder(BorderFactory.createEmptyBorder(12, 0, 6, 0));
        return l;
    }

    public static JLabel label(String text, int style, float size, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(Palette.font(style, size));
        l.setForeground(color);
        return l;
    }

    /** Rounded, flat, coloured button. */
    public static class FlatButton extends JButton {
        private Color base;

        public FlatButton(String text, Color base) {
            super(text);
            this.base = base;
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setOpaque(false);
            setForeground(Color.WHITE);
            setFont(Palette.font(Font.BOLD, 13));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(120, 36));
        }

        public void setBase(Color base) {
            this.base = base;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color c = !isEnabled() ? Palette.c(0xC5CBD5)
                    : getModel().isPressed() ? Palette.shade(base, 0.82)
                    : getModel().isRollover() ? Palette.shade(base, 0.92) : base;
            g.setColor(c);
            g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 12, 12));
            g.dispose();
            super.paintComponent(g0);
        }
    }

    /** Segmented-control style toggle used in the header. */
    public static class PillToggle extends JToggleButton {
        public PillToggle(String text) {
            super(text);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setOpaque(false);
            setFont(Palette.font(Font.BOLD, 13));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(130, 32));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (isSelected()) {
                g.setColor(Color.WHITE);
                g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), getHeight(), getHeight()));
                setForeground(Palette.HEADER_A);
            } else {
                g.setColor(getModel().isRollover() ? new Color(255, 255, 255, 40) : new Color(255, 255, 255, 18));
                g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), getHeight(), getHeight()));
                setForeground(new Color(220, 228, 245));
            }
            g.dispose();
            super.paintComponent(g0);
        }
    }

    /** Statistic tile: big value + caption on a soft rounded background. */
    public static class Tile extends JPanel {
        private final JLabel value = new JLabel("-");

        public Tile(String caption) {
            super(new BorderLayout());
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            value.setFont(Palette.font(Font.BOLD, 18));
            value.setForeground(Palette.TEXT);
            JLabel cap = new JLabel(caption);
            cap.setFont(Palette.font(Font.PLAIN, 11));
            cap.setForeground(Palette.MUTED);
            add(value, BorderLayout.CENTER);
            add(cap, BorderLayout.SOUTH);
        }

        public void setValue(String text) {
            value.setText(text);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Palette.PANEL_ALT);
            g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 12, 12));
            g.dispose();
            super.paintComponent(g0);
        }
    }
}
