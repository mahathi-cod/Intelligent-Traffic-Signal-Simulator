package com.jayanagar.traffic.ui;

import com.jayanagar.traffic.model.Axis;
import com.jayanagar.traffic.model.Intersection;
import com.jayanagar.traffic.signal.TrafficSignal;
import com.jayanagar.traffic.signal.TrafficSignal.Phase;
import com.jayanagar.traffic.sim.SimClock;
import com.jayanagar.traffic.sim.Simulation;
import com.jayanagar.traffic.sim.Statistics;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

/** Live statistics tiles, per-junction table and the event log. */
public class StatsPanel extends JPanel {
    private Simulation sim;
    private final UiKit.Tile time = new UiKit.Tile("Simulated time");
    private final UiKit.Tile active = new UiKit.Tile("Vehicles on road");
    private final UiKit.Tile throughput = new UiKit.Tile("Throughput / min");
    private final UiKit.Tile avgWait = new UiKit.Tile("Avg wait / vehicle");
    private final UiKit.Tile exited = new UiKit.Tile("Trips completed");
    private final UiKit.Tile safety = new UiKit.Tile("Interlock blocks");
    private final JunctionModel model = new JunctionModel();
    private final JTextArea logArea = new JTextArea();

    public StatsPanel(Simulation sim) {
        super(new BorderLayout());
        this.sim = sim;
        setBackground(Palette.PANEL);
        setBorder(BorderFactory.createEmptyBorder(0, 18, 14, 18));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(UiKit.section("Live statistics"), BorderLayout.NORTH);
        JPanel tiles = new JPanel(new GridLayout(3, 2, 8, 8));
        tiles.setOpaque(false);
        tiles.add(time);
        tiles.add(active);
        tiles.add(throughput);
        tiles.add(avgWait);
        tiles.add(exited);
        tiles.add(safety);
        top.add(tiles, BorderLayout.CENTER);

        JTable table = new JTable(model);
        table.setRowHeight(22);
        table.setFont(Palette.font(Font.PLAIN, 12));
        table.getTableHeader().setFont(Palette.font(Font.BOLD, 11));
        table.setShowVerticalLines(false);
        table.setGridColor(Palette.BORDER);
        table.setFocusable(false);
        table.setRowSelectionAllowed(false);
        int[] widths = {112, 82, 40, 34, 34, 40};
        for (int c = 0; c < widths.length; c++) {
            table.getColumnModel().getColumn(c).setPreferredWidth(widths[c]);
        }
        table.getTableHeader().setToolTipText("NS / EW = vehicles queued on each axis, Grn = last green time");
        table.getColumnModel().getColumn(1).setCellRenderer(new PhaseRenderer());
        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        for (int c = 2; c < model.getColumnCount(); c++) {
            table.getColumnModel().getColumn(c).setCellRenderer(center);
        }
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createLineBorder(Palette.BORDER));
        tableScroll.setPreferredSize(new Dimension(300, 9 * 22 + 26));

        JPanel tableBox = new JPanel(new BorderLayout());
        tableBox.setOpaque(false);
        tableBox.add(UiKit.section("Junctions"), BorderLayout.NORTH);
        tableBox.add(tableScroll, BorderLayout.CENTER);

        logArea.setEditable(false);
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        logArea.setBackground(Palette.c(0x111827));
        logArea.setForeground(Palette.c(0xD1D5DB));
        logArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createEmptyBorder());
        logScroll.setPreferredSize(new Dimension(300, 120));

        JPanel logBox = new JPanel(new BorderLayout());
        logBox.setOpaque(false);
        logBox.add(UiKit.section("Event log"), BorderLayout.NORTH);
        logBox.add(logScroll, BorderLayout.CENTER);

        JPanel middle = new JPanel(new BorderLayout());
        middle.setOpaque(false);
        middle.add(tableBox, BorderLayout.NORTH);
        middle.add(logBox, BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);
        add(middle, BorderLayout.CENTER);
        refresh();
    }

    public void setSimulation(Simulation sim) {
        this.sim = sim;
        refresh();
    }

    public void refresh() {
        double now = sim.getClock().now();
        Statistics st = sim.getStats();
        time.setValue(SimClock.format(now));
        active.setValue(String.valueOf(st.getActive()));
        throughput.setValue(String.valueOf(st.getThroughputPerMinute(now)));
        avgWait.setValue(String.format("%.1f s", st.getAverageWait()));
        exited.setValue(String.valueOf(st.getExited()));
        safety.setValue(String.valueOf(st.getSafetyBlocks()));
        model.fireTableRowsUpdated(0, model.getRowCount() - 1);
    }

    public void appendLog(String line) {
        logArea.append(line + "\n");
        int lines = logArea.getLineCount();
        if (lines > 300) {
            try {
                int end = logArea.getLineEndOffset(lines - 300);
                logArea.replaceRange("", 0, end);
            } catch (javax.swing.text.BadLocationException ignored) {
                // nothing to trim
            }
        }
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    public void clearLog() {
        logArea.setText("");
    }

    private final class JunctionModel extends AbstractTableModel {
        private final String[] cols = {"Junction", "Phase", "Left", "NS", "EW", "Grn"};

        @Override
        public int getRowCount() {
            return 9;
        }

        @Override
        public int getColumnCount() {
            return cols.length;
        }

        @Override
        public String getColumnName(int c) {
            return cols[c];
        }

        @Override
        public Object getValueAt(int row, int col) {
            List<Intersection> js = sim.getNetwork().getIntersections();
            Intersection j = js.get(row);
            TrafficSignal s = j.getSignal();
            return switch (col) {
                case 0 -> j.getShortName();
                case 1 -> s.getPhase();
                case 2 -> (int) Math.ceil(s.remaining(sim.getClock().now())) + "s";
                case 3 -> j.queue(Axis.NS);
                case 4 -> j.queue(Axis.EW);
                default -> j.getLastGreenTime() > 0 ? (int) Math.round(j.getLastGreenTime()) + "s" : "-";
            };
        }
    }

    private static final class PhaseRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int col) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(table, value, selected, focus, row, col);
            Phase p = (Phase) value;
            l.setText(p.label());
            Color c = Palette.light(p.color);
            l.setBackground(Palette.mix(c, Color.WHITE, 0.72));
            l.setForeground(Palette.shade(c, 0.55));
            l.setFont(Palette.font(Font.BOLD, 11));
            l.setHorizontalAlignment(SwingConstants.CENTER);
            return l;
        }
    }
}
