package com.jayanagar.traffic.ui;

import com.jayanagar.traffic.model.Axis;
import com.jayanagar.traffic.model.Block;
import com.jayanagar.traffic.model.BlockKind;
import com.jayanagar.traffic.model.Direction;
import com.jayanagar.traffic.model.Intersection;
import com.jayanagar.traffic.model.Lane;
import com.jayanagar.traffic.model.RoadNetwork;
import com.jayanagar.traffic.model.VehicleType;
import com.jayanagar.traffic.signal.TrafficSignal;
import com.jayanagar.traffic.sim.SimClock;
import com.jayanagar.traffic.sim.Simulation;
import com.jayanagar.traffic.sim.VehicleSnapshot;
import com.jayanagar.traffic.ui.CityScenery.Building;
import com.jayanagar.traffic.ui.CityScenery.Label;
import com.jayanagar.traffic.ui.CityScenery.Tree;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JPanel;

/**
 * Flat top-down street map with a live "traffic layer" (lane congestion),
 * signal states at every approach and a hover card per junction.
 */
public class MapView extends JPanel {
    private static final double S = RoadNetwork.SIZE;

    private volatile Simulation sim;
    private final CityScenery scenery;
    private double scale;
    private double ox;
    private double oy;
    private Point mouse;

    public MapView(Simulation sim, CityScenery scenery) {
        this.sim = sim;
        this.scenery = scenery;
        setBackground(Palette.c(0xE6EBF1));
        MouseAdapter m = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                mouse = e.getPoint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                mouse = null;
            }
        };
        addMouseMotionListener(m);
        addMouseListener(m);
    }

    public void setSimulation(Simulation sim) {
        this.sim = sim;
        repaint();
    }

    private double X(double x) {
        return ox + x * scale;
    }

    private double Y(double y) {
        return oy + y * scale;
    }

    private Rectangle2D r(double x0, double y0, double x1, double y1) {
        return new Rectangle2D.Double(X(x0), Y(y0), (x1 - x0) * scale, (y1 - y0) * scale);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        scale = Math.min((w - 70) / S, (h - 70) / S);
        ox = (w - S * scale) / 2;
        oy = (h - S * scale) / 2;
        Simulation s = sim;

        // land
        g.setColor(new Color(0, 0, 0, 20));
        g.fill(new RoundRectangle2D.Double(X(0) + 2, Y(0) + 4, S * scale, S * scale, 18, 18));
        g.setColor(Palette.c(0xF3F0EA));
        g.fill(new RoundRectangle2D.Double(X(0), Y(0), S * scale, S * scale, 18, 18));

        drawBlocks(g);
        drawRoads(g);
        drawTrafficLayer(g, s);
        drawVehicles(g, s);
        drawJunctions(g, s);
        drawRoadNames(g);
        drawLandmarks(g);
        drawCompassAndScale(g);
        drawLegend(g);
        drawTitle(g, s);
        drawHover(g, s);
        g.dispose();
    }

    private void drawBlocks(Graphics2D g) {
        for (Block b : scenery.blocks) {
            Color c = switch (b.kind) {
                case PARK -> Palette.c(0xCDE8C1);
                case TEMPLE -> Palette.c(0xF6E7C6);
                case BUS_STAND -> Palette.c(0xDCE3EC);
                case COMPLEX -> Palette.c(0xF5DED2);
                default -> Palette.c(0xEAE5DC);
            };
            g.setColor(c);
            g.fill(new RoundRectangle2D.Double(X(b.x0), Y(b.y0), b.width() * scale, b.height() * scale, 6, 6));
            if (b.kind == BlockKind.PARK) {
                g.setColor(Palette.c(0xEFE6D2));
                g.fill(r(b.centerX() - 1.6, b.y0, b.centerX() + 1.6, b.y1));
                g.fill(r(b.x0, b.centerY() - 1.6, b.x1, b.centerY() + 1.6));
            }
        }
        for (double[] p : scenery.ponds) {
            g.setColor(Palette.c(0xA9D8F2));
            g.fill(new Ellipse2D.Double(X(p[0] - p[2]), Y(p[1] - p[2]), 2 * p[2] * scale, 2 * p[2] * scale));
        }
        g.setStroke(new BasicStroke(1f));
        for (Building b : scenery.buildings) {
            if (b.height < 1) {
                continue;
            }
            Color fill = Palette.mix(b.color, Palette.c(0xE3DCCF), 0.65);
            g.setColor(fill);
            Rectangle2D rect = r(b.x0, b.y0, b.x1, b.y1);
            g.fill(rect);
            g.setColor(Palette.shade(fill, 0.88));
            g.draw(rect);
        }
        for (Tree t : scenery.trees) {
            g.setColor(Palette.alpha(Palette.shade(t.color, 0.95), 170));
            g.fill(new Ellipse2D.Double(X(t.x - t.r * 0.8), Y(t.y - t.r * 0.8), 1.6 * t.r * scale, 1.6 * t.r * scale));
        }
    }

    private void drawRoads(Graphics2D g) {
        double half = RoadNetwork.ROAD_HALF;
        g.setColor(Palette.c(0xC9CFD8));
        for (int i = 0; i < 3; i++) {
            double c = RoadNetwork.coord(i);
            g.fill(r(c - half - 1, 0, c + half + 1, S));
            g.fill(r(0, c - half - 1, S, c + half + 1));
        }
        g.setColor(Color.WHITE);
        for (int i = 0; i < 3; i++) {
            double c = RoadNetwork.coord(i);
            g.fill(r(c - half, 0, c + half, S));
            g.fill(r(0, c - half, S, c + half));
        }
        g.setColor(Palette.c(0xF2C14E));
        g.setStroke(new BasicStroke((float) Math.max(1, 0.4 * scale), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[] {(float) (4 * scale), (float) (4 * scale)}, 0f));
        for (int i = 0; i < 3; i++) {
            double c = RoadNetwork.coord(i);
            for (int k = 0; k < 4; k++) {
                double a = k == 0 ? 0 : RoadNetwork.coord(k - 1) + 12;
                double b = k == 3 ? S : RoadNetwork.coord(k) - 12;
                g.draw(new Line2D.Double(X(c), Y(a), X(c), Y(b)));
                g.draw(new Line2D.Double(X(a), Y(c), X(b), Y(c)));
            }
        }
    }

    private void drawTrafficLayer(Graphics2D g, Simulation s) {
        g.setStroke(new BasicStroke((float) Math.max(2, 2.4 * scale), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (Lane lane : s.getNetwork().getLanes()) {
            double d = lane.density();
            int queue = lane.queueLength();
            Color c = d > 0.55 || queue > 8 ? Palette.c(0xFF3B30) : d > 0.25 || queue > 3 ? Palette.c(0xFF9F0A) : Palette.c(0x34C759);
            double startPad = lane.getFrom() == null ? 2 : RoadNetwork.ROAD_HALF + 3;
            double endPad = lane.getTo() == null ? 2 : Lane.STOP_BACK + 1;
            double[] a = lane.pointAt(startPad);
            double[] b = lane.pointAt(lane.getLength() - endPad);
            g.setColor(Palette.alpha(c, 120));
            g.draw(new Line2D.Double(X(a[0]), Y(a[1]), X(b[0]), Y(b[1])));
        }
    }

    private void drawVehicles(Graphics2D g, Simulation s) {
        g.setStroke(new BasicStroke(0.8f));
        for (VehicleSnapshot v : s.getEngine().getSnapshot()) {
            double len = Math.max(3, v.length() * scale * 1.1);
            double wid = Math.max(2, v.width() * scale * 1.15);
            AffineTransform old = g.getTransform();
            g.translate(X(v.x()), Y(v.y()));
            g.rotate(v.angle());
            Color c = Palette.vehicleMap(v.type(), v.colorIndex());
            RoundRectangle2D shape = new RoundRectangle2D.Double(-len, -wid / 2, len, wid, wid * 0.6, wid * 0.6);
            g.setColor(c);
            g.fill(shape);
            g.setColor(Palette.shade(c, 0.6));
            g.draw(shape);
            g.setTransform(old);
            if (v.priority()) {
                g.setColor(Palette.alpha(Palette.AMBULANCE_RED, (System.currentTimeMillis() / 250) % 2 == 0 ? 90 : 30));
                double rr = 7 * scale;
                g.fill(new Ellipse2D.Double(X(v.x()) - rr, Y(v.y()) - rr, 2 * rr, 2 * rr));
            }
        }
    }

    private void drawJunctions(Graphics2D g, Simulation s) {
        double now = s.getClock().now();
        g.setFont(Palette.font(Font.BOLD, 11));
        FontMetrics fm = g.getFontMetrics();
        for (Intersection j : s.getNetwork().getIntersections()) {
            double cx = X(j.getX());
            double cy = Y(j.getY());
            for (Lane in : j.getIncomingLanes()) {
                Direction hd = in.getHeading();
                double px = j.getX() - hd.dx * (Lane.STOP_BACK - 1) + hd.dy * 3.5;
                double py = j.getY() - hd.dy * (Lane.STOP_BACK - 1) - hd.dx * 3.5;
                double rr = Math.max(3.2, 1.9 * scale);
                Color c = Palette.light(j.getSignal().lightFor(hd.axis()));
                g.setColor(Palette.alpha(c, 70));
                g.fill(new Ellipse2D.Double(X(px) - rr * 1.8, Y(py) - rr * 1.8, rr * 3.6, rr * 3.6));
                g.setColor(c);
                g.fill(new Ellipse2D.Double(X(px) - rr, Y(py) - rr, 2 * rr, 2 * rr));
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(1.2f));
                g.draw(new Ellipse2D.Double(X(px) - rr, Y(py) - rr, 2 * rr, 2 * rr));
            }
            TrafficSignal sig = j.getSignal();
            String tag = j.getCode() + "  " + (int) Math.ceil(sig.remaining(now)) + "s";
            int tw = fm.stringWidth(tag) + 12;
            double tx = cx + RoadNetwork.PLOT_INSET * scale + 2;
            double ty = cy - RoadNetwork.PLOT_INSET * scale - 18;
            g.setColor(new Color(24, 34, 61, 215));
            g.fill(new RoundRectangle2D.Double(tx, ty, tw, 16, 16, 16));
            g.setColor(Color.WHITE);
            g.drawString(tag, (float) tx + 6, (float) ty + 12);
            if (j.isLandmark()) {
                g.setColor(Palette.alpha(Palette.ACCENT, 160));
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[] {4f, 4f}, 0f));
                double rr = (RoadNetwork.ROAD_HALF + 6) * scale;
                g.draw(new Ellipse2D.Double(cx - rr, cy - rr, 2 * rr, 2 * rr));
            }
        }
    }

    private void drawRoadNames(Graphics2D g) {
        g.setFont(Palette.font(Font.BOLD | Font.ITALIC, 11));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Palette.c(0x7A8494));
        for (int i = 0; i < 3; i++) {
            double c = RoadNetwork.coord(i);
            for (int k = 0; k < 2; k++) {
                double mid = (RoadNetwork.coord(k) + RoadNetwork.coord(k + 1)) / 2;
                String main = RoadNetwork.MAINS[i];
                AffineTransform old = g.getTransform();
                g.translate(X(c), Y(mid));
                g.rotate(-Math.PI / 2);
                g.drawString(main, -fm.stringWidth(main) / 2f, fm.getAscent() / 2f - 2);
                g.setTransform(old);
                String cross = RoadNetwork.CROSSES[i];
                g.drawString(cross, (float) (X(mid) - fm.stringWidth(cross) / 2.0), (float) (Y(c) + fm.getAscent() / 2.0 - 2));
            }
        }
    }

    private void drawLandmarks(Graphics2D g) {
        g.setFont(Palette.font(Font.BOLD, 12));
        FontMetrics fm = g.getFontMetrics();
        for (Label l : scenery.labels) {
            float px = (float) X(l.x);
            float py = (float) Y(l.y);
            int w = fm.stringWidth(l.text) + 26;
            g.setColor(new Color(255, 255, 255, 235));
            g.fill(new RoundRectangle2D.Double(px - w / 2.0, py - 11, w, 22, 22, 22));
            g.setColor(l.accent);
            g.fill(new Ellipse2D.Double(px - w / 2.0 + 8, py - 4, 8, 8));
            g.setColor(Palette.TEXT);
            g.drawString(l.text, px - w / 2f + 20, py + fm.getAscent() / 2f - 2);
        }
    }

    private void drawCompassAndScale(Graphics2D g) {
        double cx = X(S) - 26;
        double cy = Y(0) + 30;
        g.setColor(new Color(255, 255, 255, 230));
        g.fill(new Ellipse2D.Double(cx - 18, cy - 18, 36, 36));
        Path2D needle = new Path2D.Double();
        needle.moveTo(cx, cy - 13);
        needle.lineTo(cx + 6, cy + 4);
        needle.lineTo(cx, cy);
        needle.lineTo(cx - 6, cy + 4);
        needle.closePath();
        g.setColor(Palette.DANGER);
        g.fill(needle);
        g.setColor(Palette.TEXT);
        g.setFont(Palette.font(Font.BOLD, 10));
        g.drawString("N", (float) cx - 3, (float) cy + 15);

        double bar = 50 * scale;
        double bx = X(S) - bar - 16;
        double by = Y(S) - 16;
        g.setColor(new Color(255, 255, 255, 220));
        g.fill(new RoundRectangle2D.Double(bx - 8, by - 16, bar + 16, 24, 10, 10));
        g.setColor(Palette.TEXT);
        g.setStroke(new BasicStroke(2f));
        g.draw(new Line2D.Double(bx, by, bx + bar, by));
        g.draw(new Line2D.Double(bx, by - 4, bx, by + 2));
        g.draw(new Line2D.Double(bx + bar, by - 4, bx + bar, by + 2));
        g.setFont(Palette.font(Font.PLAIN, 10));
        g.drawString("50 m", (float) (bx + bar / 2 - 11), (float) by - 5);
    }

    private void drawLegend(Graphics2D g) {
        int x = (int) X(0) + 12;
        int y = (int) Y(S) - 112;
        g.setColor(new Color(255, 255, 255, 235));
        g.fill(new RoundRectangle2D.Double(x, y, 170, 100, 14, 14));
        g.setFont(Palette.font(Font.BOLD, 10));
        g.setColor(Palette.MUTED);
        g.drawString("TRAFFIC", x + 10, y + 16);
        g.setFont(Palette.font(Font.PLAIN, 11));
        String[] names = {"Free flow", "Slow", "Congested"};
        Color[] cols = {Palette.c(0x34C759), Palette.c(0xFF9F0A), Palette.c(0xFF3B30)};
        for (int i = 0; i < 3; i++) {
            g.setColor(cols[i]);
            g.fill(new RoundRectangle2D.Double(x + 10, y + 24 + i * 16, 18, 6, 6, 6));
            g.setColor(Palette.TEXT);
            g.drawString(names[i], x + 34, y + 31 + i * 16);
        }
        int vx = x + 100;
        int vy = y + 24;
        for (VehicleType t : VehicleType.values()) {
            g.setColor(Palette.vehicleMap(t, 1));
            g.fill(new RoundRectangle2D.Double(vx, vy, 10, 6, 4, 4));
            g.setColor(Palette.TEXT);
            g.drawString(t == VehicleType.AUTO ? "Auto" : t == VehicleType.BUS ? "Bus" : t == VehicleType.BIKE ? "Bike" : t.getLabel(), vx + 14, vy + 7);
            vy += 14;
        }
    }

    private void drawTitle(Graphics2D g, Simulation s) {
        int x = 16;
        int y = 16;
        g.setColor(new Color(255, 255, 255, 235));
        g.fill(new RoundRectangle2D.Double(x, y, 260, 58, 14, 14));
        g.setColor(Palette.ACCENT);
        g.setFont(Palette.font(Font.BOLD, 10));
        g.drawString("MAP VIEW", x + 12, y + 18);
        g.setColor(Palette.TEXT);
        g.setFont(Palette.font(Font.BOLD, 13));
        g.drawString("Jayanagar 4th Block · live traffic", x + 12, y + 36);
        g.setColor(Palette.MUTED);
        g.setFont(Palette.font(Font.PLAIN, 11));
        g.drawString("Sim " + SimClock.format(s.getClock().now()) + "  ·  hover a junction for details", x + 12, y + 51);
    }

    private void drawHover(Graphics2D g, Simulation s) {
        Point m = mouse;
        if (m == null) {
            return;
        }
        Intersection best = null;
        double bestD = 18 * scale;
        for (Intersection j : s.getNetwork().getIntersections()) {
            double d = Math.hypot(X(j.getX()) - m.x, Y(j.getY()) - m.y);
            if (d < bestD) {
                bestD = d;
                best = j;
            }
        }
        if (best == null) {
            return;
        }
        double now = s.getClock().now();
        TrafficSignal sig = best.getSignal();
        String[] lines = {
            best.getCode() + " · " + best.getName(),
            "Phase: " + sig.getPhase().label() + "  (" + (int) Math.ceil(sig.remaining(now)) + " s left)",
            "Queue  N-S: " + best.queue(Axis.NS) + "   E-W: " + best.queue(Axis.EW),
            "Last green: " + (int) best.getLastGreenTime() + " s   Crossed: " + s.getStats().getCrossings(best.getId())
        };
        g.setFont(Palette.font(Font.PLAIN, 12));
        FontMetrics fm = g.getFontMetrics();
        int w = 0;
        for (String l : lines) {
            w = Math.max(w, fm.stringWidth(l));
        }
        w += 24;
        int h = lines.length * 18 + 14;
        int x = Math.min(m.x + 16, getWidth() - w - 8);
        int y = Math.min(m.y + 16, getHeight() - h - 8);
        g.setColor(new Color(0, 0, 0, 40));
        g.fill(new RoundRectangle2D.Double(x + 2, y + 3, w, h, 12, 12));
        g.setColor(new Color(24, 34, 61, 240));
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 12, 12));
        for (int i = 0; i < lines.length; i++) {
            g.setColor(i == 0 ? Color.WHITE : Palette.c(0xC9D2E3));
            g.setFont(Palette.font(i == 0 ? Font.BOLD : Font.PLAIN, 12));
            g.drawString(lines[i], x + 12, y + 22 + i * 18);
        }
    }
}
