package com.jayanagar.traffic.ui;

import com.jayanagar.traffic.model.Block;
import com.jayanagar.traffic.model.Direction;
import com.jayanagar.traffic.model.Intersection;
import com.jayanagar.traffic.model.Lane;
import com.jayanagar.traffic.model.LightColor;
import com.jayanagar.traffic.model.RoadNetwork;
import com.jayanagar.traffic.model.VehicleType;
import com.jayanagar.traffic.sim.SimClock;
import com.jayanagar.traffic.sim.Simulation;
import com.jayanagar.traffic.sim.VehicleSnapshot;
import com.jayanagar.traffic.ui.CityScenery.Building;
import com.jayanagar.traffic.ui.CityScenery.Label;
import com.jayanagar.traffic.ui.CityScenery.Tree;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import javax.swing.JPanel;

/**
 * Bird's-eye "3D" view: an isometric projection of the Jayanagar grid drawn
 * with Java2D. Buildings, trees, signal poles and vehicles are extruded
 * prisms, depth-sorted back to front (painter's algorithm).
 */
public class IsometricView extends JPanel {
    private static final double COS = Math.cos(Math.PI / 6);
    private static final double SIN = 0.5;
    private static final double S = RoadNetwork.SIZE;
    private static final double VEH_SCALE = 1.35;

    private volatile Simulation sim;
    private final CityScenery scenery;

    private double zoomFactor = 1.0;
    private double panX;
    private double panY;
    private double z;
    private double ox;
    private double oy;
    private Point dragFrom;
    private double dragPanX;
    private double dragPanY;

    private record Item(double depth, Runnable painter) {
    }

    public IsometricView(Simulation sim, CityScenery scenery) {
        this.sim = sim;
        this.scenery = scenery;
        setBackground(Palette.SKY_BOTTOM);
        setDoubleBuffered(true);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                dragFrom = e.getPoint();
                dragPanX = panX;
                dragPanY = panY;
                setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                dragFrom = null;
                setCursor(Cursor.getDefaultCursor());
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (dragFrom != null) {
                    panX = dragPanX + e.getX() - dragFrom.x;
                    panY = dragPanY + e.getY() - dragFrom.y;
                    repaint();
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    zoomFactor = 1;
                    panX = 0;
                    panY = 0;
                    repaint();
                }
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                zoomAt(e.getPoint(), e.getPreciseWheelRotation() < 0 ? 1.15 : 1 / 1.15);
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);
    }

    public void setSimulation(Simulation sim) {
        this.sim = sim;
        repaint();
    }

    // ----------------------------------------------------------- projection

    private void computeTransform() {
        double w = Math.max(1, getWidth());
        double h = Math.max(1, getHeight());
        double base = Math.min(w / (2 * S * COS * 1.05), h / ((S + 70) * 1.05));
        z = base * zoomFactor;
        ox = w / 2 + panX;
        oy = h / 2 - S * SIN * z + 16 * z + panY;
    }

    private void zoomAt(Point p, double factor) {
        double nf = Math.max(0.6, Math.min(8, zoomFactor * factor));
        computeTransform();
        double vx = (p.x - ox) / z;
        double vy = (p.y - oy) / z;
        zoomFactor = nf;
        computeTransform();
        panX += (p.x - vx * z) - ox;
        panY += (p.y - vy * z) - oy;
        repaint();
    }

    private double sx(double x, double y) {
        return ox + (x - y) * COS * z;
    }

    private double sy(double x, double y, double h) {
        return oy + (x + y) * SIN * z - h * z;
    }

    private Path2D poly(double[] xs, double[] ys, double h) {
        Path2D p = new Path2D.Double();
        p.moveTo(sx(xs[0], ys[0]), sy(xs[0], ys[0], h));
        for (int i = 1; i < xs.length; i++) {
            p.lineTo(sx(xs[i], ys[i]), sy(xs[i], ys[i], h));
        }
        p.closePath();
        return p;
    }

    private Path2D rect(double x0, double y0, double x1, double y1, double h) {
        return poly(new double[] {x0, x1, x1, x0}, new double[] {y0, y0, y1, y1}, h);
    }

    private Path2D quad(double xa, double ya, double za, double xb, double yb, double zb,
                        double xc, double yc, double zc, double xd, double yd, double zd) {
        Path2D p = new Path2D.Double();
        p.moveTo(sx(xa, ya), sy(xa, ya, za));
        p.lineTo(sx(xb, yb), sy(xb, yb, zb));
        p.lineTo(sx(xc, yc), sy(xc, yc, zc));
        p.lineTo(sx(xd, yd), sy(xd, yd, zd));
        p.closePath();
        return p;
    }

    /** Draws an extruded polygon: the side faces turned to the viewer, then the top. */
    private void prism(Graphics2D g, double[] fx, double[] fy, double z0, double z1, Color side, Color top) {
        int n = fx.length;
        double area = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            area += fx[i] * fy[j] - fx[j] * fy[i];
        }
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double ex = fx[j] - fx[i];
            double ey = fy[j] - fy[i];
            double nx = area > 0 ? ey : -ey;
            double ny = area > 0 ? -ex : ex;
            if (nx + ny <= 1e-9) {
                continue;
            }
            double len = Math.abs(nx) + Math.abs(ny);
            double eastness = Math.max(0, nx) / len;
            g.setColor(Palette.shade(side, 0.68 + 0.17 * eastness));
            g.fill(quad(fx[i], fy[i], z0, fx[j], fy[j], z0, fx[j], fy[j], z1, fx[i], fy[i], z1));
        }
        g.setColor(top);
        g.fill(poly(fx, fy, z1));
    }

    private void box(Graphics2D g, double x0, double y0, double x1, double y1, double z0, double z1, Color side, Color top) {
        prism(g, new double[] {x0, x1, x1, x0}, new double[] {y0, y0, y1, y1}, z0, z1, side, top);
    }

    // ---------------------------------------------------------------- paint

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        computeTransform();
        g.setPaint(new GradientPaint(0, 0, Palette.SKY_TOP, 0, getHeight(), Palette.SKY_BOTTOM));
        g.fillRect(0, 0, getWidth(), getHeight());

        Simulation s = sim;
        drawSlab(g);
        drawPlots(g);
        drawRoads(g);
        drawMarkings(g, s.getNetwork());
        drawShadows(g);

        long t = System.currentTimeMillis();
        List<Item> items = new ArrayList<>(1024);
        for (Building b : scenery.buildings) {
            items.add(new Item(b.depth(), () -> drawBuilding(g, b)));
        }
        for (Tree tr : scenery.trees) {
            items.add(new Item(tr.x + tr.y, () -> drawTree(g, tr)));
        }
        for (Intersection j : s.getNetwork().getIntersections()) {
            for (Lane in : j.getIncomingLanes()) {
                double[] p = signalPos(j, in.getHeading());
                LightColor light = j.getSignal().lightFor(in.getHeading().axis());
                items.add(new Item(p[0] + p[1], () -> drawSignal(g, p, light)));
            }
        }
        for (VehicleSnapshot v : s.getEngine().getSnapshot()) {
            double len = v.length() * VEH_SCALE;
            double cx = v.x() - Math.cos(v.angle()) * len / 2;
            double cy = v.y() - Math.sin(v.angle()) * len / 2;
            items.add(new Item(cx + cy, () -> drawVehicle(g, v, cx, cy, t)));
        }
        items.sort(Comparator.comparingDouble(Item::depth));
        for (Item it : items) {
            it.painter().run();
        }

        drawJunctionTags(g, s);
        drawLabels(g);
        drawHud(g, s);
        g.dispose();
    }

    private void drawSlab(Graphics2D g) {
        double d = 9;
        // soft drop shadow under the diorama
        g.setColor(new Color(40, 60, 90, 28));
        g.fill(quad(0, S + 6, -d - 2, S + 6, S + 6, -d - 2, S + 6, 0, -d - 2, S, 0, -d));
        g.setColor(Palette.shade(Palette.EARTH, 0.80));
        g.fill(quad(0, S, 0, S, S, 0, S, S, -d, 0, S, -d));
        g.setColor(Palette.shade(Palette.EARTH, 0.95));
        g.fill(quad(S, 0, 0, S, S, 0, S, S, -d, S, 0, -d));
        g.setColor(Palette.GRASS);
        g.fill(rect(0, 0, S, S, 0));
    }

    private void drawPlots(Graphics2D g) {
        for (Block b : scenery.blocks) {
            Color c = switch (b.kind) {
                case PARK -> Palette.PARK;
                case TEMPLE -> Palette.TEMPLE_GROUND;
                case BUS_STAND -> Palette.BUS_GROUND;
                case COMPLEX -> Palette.COMPLEX_GROUND;
                default -> Palette.PAVEMENT;
            };
            g.setColor(c);
            g.fill(rect(b.x0, b.y0, b.x1, b.y1, 0));
            if (b.kind == com.jayanagar.traffic.model.BlockKind.PARK) {
                g.setColor(Palette.PARK_PATH);
                double cx = b.centerX();
                double cy = b.centerY();
                g.fill(rect(cx - 1.6, b.y0, cx + 1.6, b.y1, 0));
                g.fill(rect(b.x0, cy - 1.6, b.x1, cy + 1.6, 0));
            }
        }
        for (double[] pond : scenery.ponds) {
            g.setColor(Palette.shade(Palette.WATER, 0.85));
            g.fill(circle(pond[0], pond[1], pond[2] + 1.2, 0));
            g.setColor(Palette.WATER);
            g.fill(circle(pond[0], pond[1], pond[2], 0));
            g.setColor(new Color(255, 255, 255, 110));
            g.fill(circle(pond[0] - pond[2] * 0.3, pond[1] - pond[2] * 0.3, pond[2] * 0.25, 0));
        }
    }

    private Path2D circle(double cx, double cy, double r, double h) {
        int n = 28;
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            xs[i] = cx + Math.cos(a) * r;
            ys[i] = cy + Math.sin(a) * r;
        }
        return poly(xs, ys, h);
    }

    private void drawRoads(Graphics2D g) {
        double side = RoadNetwork.PLOT_INSET;
        double half = RoadNetwork.ROAD_HALF;
        g.setColor(Palette.SIDEWALK);
        for (int i = 0; i < 3; i++) {
            double c = RoadNetwork.coord(i);
            g.fill(rect(c - side, 0, c + side, S, 0));
            g.fill(rect(0, c - side, S, c + side, 0));
        }
        g.setColor(Palette.KERB);
        for (int i = 0; i < 3; i++) {
            double c = RoadNetwork.coord(i);
            g.fill(rect(c - half - 0.6, 0, c + half + 0.6, S, 0));
            g.fill(rect(0, c - half - 0.6, S, c + half + 0.6, 0));
        }
        g.setColor(Palette.ROAD);
        for (int i = 0; i < 3; i++) {
            double c = RoadNetwork.coord(i);
            g.fill(rect(c - half, 0, c + half, S, 0));
            g.fill(rect(0, c - half, S, c + half, 0));
        }
    }

    private void drawMarkings(Graphics2D g, RoadNetwork net) {
        g.setColor(Palette.MARKING);
        g.setStroke(new BasicStroke((float) Math.max(0.8, 0.35 * z), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        for (int i = 0; i < 3; i++) {
            double c = RoadNetwork.coord(i);
            for (double t = 0; t < S; t += 8) {
                if (nearAnyJunction(t + 2)) {
                    continue;
                }
                g.draw(new Line2D.Double(sx(c, t), sy(c, t, 0), sx(c, t + 4), sy(c, t + 4, 0)));
                g.draw(new Line2D.Double(sx(t, c), sy(t, c, 0), sx(t + 4, c), sy(t + 4, c, 0)));
            }
        }
        for (Intersection j : net.getIntersections()) {
            for (Lane in : j.getIncomingLanes()) {
                Direction h = in.getHeading();
                double ax = -h.dx;
                double ay = -h.dy;
                double lx = h.dy;   // left of heading
                double ly = -h.dx;
                // zebra crossing across the whole arm
                g.setColor(Palette.MARKING);
                for (double l = -6.2; l < 6.2; l += 1.6) {
                    double x0 = j.getX() + ax * 7.8 + lx * l;
                    double y0 = j.getY() + ay * 7.8 + ly * l;
                    double x1 = j.getX() + ax * 10.4 + lx * (l + 0.8);
                    double y1 = j.getY() + ay * 10.4 + ly * (l + 0.8);
                    g.fill(rect(Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1), 0));
                }
                // stop line on the incoming (left) half
                double sxA = j.getX() + ax * Lane.STOP_BACK + lx * 0.4;
                double syA = j.getY() + ay * Lane.STOP_BACK + ly * 0.4;
                double sxB = j.getX() + ax * Lane.STOP_BACK + lx * 6.8;
                double syB = j.getY() + ay * Lane.STOP_BACK + ly * 6.8;
                g.setStroke(new BasicStroke((float) Math.max(1, 0.55 * z)));
                g.draw(new Line2D.Double(sx(sxA, syA), sy(sxA, syA, 0), sx(sxB, syB), sy(sxB, syB, 0)));
            }
        }
    }

    private static boolean nearAnyJunction(double t) {
        for (int i = 0; i < 3; i++) {
            if (Math.abs(t - RoadNetwork.coord(i)) < 13) {
                return true;
            }
        }
        return false;
    }

    private void drawShadows(Graphics2D g) {
        g.setColor(new Color(30, 45, 70, 30));
        for (Building b : scenery.buildings) {
            double top = b.zBase + b.height;
            double dx = -top * 0.42;
            double dy = top * 0.18;
            double[][] pts = {
                {b.x0, b.y0}, {b.x1, b.y0}, {b.x1, b.y1}, {b.x0, b.y1},
                {b.x0 + dx, b.y0 + dy}, {b.x1 + dx, b.y0 + dy}, {b.x1 + dx, b.y1 + dy}, {b.x0 + dx, b.y1 + dy}
            };
            double[][] hull = convexHull(pts);
            double[] xs = new double[hull.length];
            double[] ys = new double[hull.length];
            for (int i = 0; i < hull.length; i++) {
                xs[i] = hull[i][0];
                ys[i] = hull[i][1];
            }
            g.fill(poly(xs, ys, 0));
        }
        for (Tree t : scenery.trees) {
            g.fill(circle(t.x - t.h * 0.3, t.y + t.h * 0.12, t.r, 0));
        }
    }

    private static double[][] convexHull(double[][] pts) {
        double[][] p = pts.clone();
        Arrays.sort(p, (a, b) -> a[0] != b[0] ? Double.compare(a[0], b[0]) : Double.compare(a[1], b[1]));
        double[][] hull = new double[p.length * 2][];
        int k = 0;
        for (double[] pt : p) {
            while (k >= 2 && cross(hull[k - 2], hull[k - 1], pt) <= 0) {
                k--;
            }
            hull[k++] = pt;
        }
        for (int i = p.length - 2, lower = k + 1; i >= 0; i--) {
            while (k >= lower && cross(hull[k - 2], hull[k - 1], p[i]) <= 0) {
                k--;
            }
            hull[k++] = p[i];
        }
        return Arrays.copyOf(hull, Math.max(0, k - 1));
    }

    private static double cross(double[] o, double[] a, double[] b) {
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
    }

    // -------------------------------------------------------------- objects

    private void drawBuilding(Graphics2D g, Building b) {
        double top = b.zBase + b.height;
        box(g, b.x0, b.y0, b.x1, b.y1, b.zBase, top, b.color, b.roof);
        if (b.windows) {
            Color glass = Palette.alpha(Palette.mix(Palette.GLASS, b.color, 0.25), 200);
            g.setColor(glass);
            double floorH = b.height < 4 ? 1.6 : 3.2;
            double start = b.height < 4 ? 1.4 : 1.3;
            double winH = b.height < 4 ? 1.0 : 1.5;
            for (double zz = b.zBase + start; zz + winH < top - 0.5; zz += floorH) {
                g.fill(quad(b.x1, b.y0 + 1.2, zz, b.x1, b.y1 - 1.2, zz, b.x1, b.y1 - 1.2, zz + winH, b.x1, b.y0 + 1.2, zz + winH));
                g.fill(quad(b.x0 + 1.2, b.y1, zz, b.x1 - 1.2, b.y1, zz, b.x1 - 1.2, b.y1, zz + winH, b.x0 + 1.2, b.y1, zz + winH));
            }
        }
        if (b.waterTank) {
            double tx = b.x0 + 2.2;
            double ty = b.y0 + 2.2;
            box(g, tx, ty, tx + 1.8, ty + 1.8, top, top + 1.6, Palette.c(0x2C2C2C), Palette.c(0x3A3A3A));
        }
    }

    private void drawTree(Graphics2D g, Tree t) {
        box(g, t.x - 0.25, t.y - 0.25, t.x + 0.25, t.y + 0.25, 0, t.h * 0.55, Palette.TRUNK, Palette.TRUNK);
        double cx = sx(t.x, t.y);
        double cy = sy(t.x, t.y, t.h * 0.78);
        double r = t.r * z;
        g.setColor(Palette.shade(t.color, 0.82));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
        g.setColor(t.color);
        double r2 = r * 0.78;
        g.fill(new Ellipse2D.Double(cx - r2 - r * 0.18, cy - r2 - r * 0.22, 2 * r2, 2 * r2));
        g.setColor(Palette.alpha(Color.WHITE, 60));
        double r3 = r * 0.3;
        g.fill(new Ellipse2D.Double(cx - r * 0.55 - r3, cy - r * 0.55 - r3, 2 * r3, 2 * r3));
    }

    /** Signal pole stands on the left kerb before the stop line (left-hand traffic). */
    private static double[] signalPos(Intersection j, Direction h) {
        double back = RoadNetwork.ROAD_HALF + 4.6;
        double side = RoadNetwork.ROAD_HALF + 1.6;
        return new double[] {j.getX() - h.dx * back + h.dy * side, j.getY() - h.dy * back - h.dx * side};
    }

    private void drawSignal(Graphics2D g, double[] p, LightColor light) {
        double x = p[0];
        double y = p[1];
        box(g, x - 0.18, y - 0.18, x + 0.18, y + 0.18, 0, 4.4, Palette.POLE, Palette.POLE);
        box(g, x - 0.5, y - 0.5, x + 0.5, y + 0.5, 4.2, 7.0, Palette.SIGNAL_HEAD, Palette.shade(Palette.SIGNAL_HEAD, 1.3));
        LightColor[] order = {LightColor.RED, LightColor.YELLOW, LightColor.GREEN};
        double[] heights = {6.45, 5.6, 4.75};
        double r = Math.max(1.1, 0.34 * z);
        for (int i = 0; i < 3; i++) {
            double lx = sx(x + 0.5, y + 0.5);
            double ly = sy(x + 0.5, y + 0.5, heights[i]);
            Color c = Palette.light(order[i]);
            if (order[i] == light) {
                float gr = (float) (r * 4.2);
                g.setPaint(new RadialGradientPaint((float) lx, (float) ly, gr,
                        new float[] {0f, 1f}, new Color[] {Palette.alpha(c, 150), Palette.alpha(c, 0)}));
                g.fill(new Ellipse2D.Double(lx - gr, ly - gr, 2 * gr, 2 * gr));
                g.setColor(c);
            } else {
                g.setColor(Palette.shade(c, 0.32));
            }
            g.fill(new Ellipse2D.Double(lx - r, ly - r, 2 * r, 2 * r));
        }
    }

    /** Footprint of a rotated rectangle: along-axis a0..a1, half width hw. */
    private static double[][] footprint(double cx, double cy, double dx, double dy, double a0, double a1, double hw) {
        double lx = -dy;
        double ly = dx;
        return new double[][] {
            {cx + dx * a0 - lx * hw, cx + dx * a1 - lx * hw, cx + dx * a1 + lx * hw, cx + dx * a0 + lx * hw},
            {cy + dy * a0 - ly * hw, cy + dy * a1 - ly * hw, cy + dy * a1 + ly * hw, cy + dy * a0 + ly * hw}
        };
    }

    private void part(Graphics2D g, double cx, double cy, double dx, double dy, double a0, double a1, double hw,
                      double z0, double z1, Color side, Color top) {
        double[][] f = footprint(cx, cy, dx, dy, a0, a1, hw);
        prism(g, f[0], f[1], z0, z1, side, top);
    }

    private void drawVehicle(Graphics2D g, VehicleSnapshot v, double cx, double cy, long now) {
        double len = v.length() * VEH_SCALE;
        double hw = v.width() * VEH_SCALE / 2;
        double h = v.height() * VEH_SCALE;
        double dx = Math.cos(v.angle());
        double dy = Math.sin(v.angle());
        double l2 = len / 2;
        Color body = Palette.vehicleBody(v.type(), v.colorIndex());

        // ground shadow
        double[][] sh = footprint(cx - 0.5, cy + 0.3, dx, dy, -l2, l2, hw + 0.2);
        g.setColor(new Color(20, 30, 50, 45));
        g.fill(poly(sh[0], sh[1], 0));

        switch (v.type()) {
            case CAR -> {
                part(g, cx, cy, dx, dy, -l2, l2, hw, 0.3, h * 0.55, body, Palette.shade(body, 1.05));
                part(g, cx, cy, dx, dy, -l2 * 0.62, l2 * 0.32, hw * 0.86, h * 0.55, h, Palette.GLASS,
                        Palette.shade(body, 1.12));
            }
            case BUS -> {
                part(g, cx, cy, dx, dy, -l2, l2, hw, 0.35, h * 0.42, body, body);
                part(g, cx, cy, dx, dy, -l2, l2, hw, h * 0.42, h * 0.78, Palette.GLASS, body);
                part(g, cx, cy, dx, dy, -l2, l2, hw, h * 0.78, h, body, Palette.shade(body, 1.18));
            }
            case AUTO -> {
                part(g, cx, cy, dx, dy, -l2, l2, hw, 0.3, h * 0.5, Palette.AUTO_BODY, Palette.AUTO_BODY);
                part(g, cx, cy, dx, dy, -l2, l2 * 0.35, hw * 0.96, h * 0.5, h, Palette.shade(Palette.AUTO_TOP, 0.9),
                        Palette.AUTO_TOP);
            }
            case BIKE -> {
                part(g, cx, cy, dx, dy, -l2, l2, hw, 0.3, h * 0.45, Palette.BIKE, Palette.BIKE);
                Color shirt = Palette.CAR_COLORS[v.colorIndex() % Palette.CAR_COLORS.length];
                part(g, cx, cy, dx, dy, -l2 * 0.35, l2 * 0.2, hw * 1.1, h * 0.45, h * 0.88, shirt, shirt);
                part(g, cx, cy, dx, dy, -l2 * 0.2, l2 * 0.1, hw * 0.7, h * 0.88, h, Palette.c(0x222222),
                        Palette.c(0x333333));
            }
            case AMBULANCE -> {
                part(g, cx, cy, dx, dy, -l2, l2, hw, 0.35, h * 0.42, Palette.AMBULANCE, Palette.AMBULANCE);
                part(g, cx, cy, dx, dy, -l2, l2, hw, h * 0.42, h * 0.54, Palette.AMBULANCE_RED, Palette.AMBULANCE_RED);
                part(g, cx, cy, dx, dy, -l2, l2 * 0.55, hw, h * 0.54, h * 0.9, Palette.AMBULANCE, Palette.c(0xF2F2F2));
                boolean flash = (now / 220) % 2 == 0;
                Color beacon = flash ? Palette.AMBULANCE_RED : Palette.c(0x3A86FF);
                part(g, cx, cy, dx, dy, l2 * 0.2, l2 * 0.45, hw * 0.6, h * 0.9, h, beacon, beacon);
                double bx = cx + dx * l2 * 0.32;
                double by = cy + dy * l2 * 0.32;
                float gr = (float) Math.max(6, 3.2 * z);
                float px = (float) sx(bx, by);
                float py = (float) sy(bx, by, h);
                g.setPaint(new RadialGradientPaint(px, py, gr, new float[] {0f, 1f},
                        new Color[] {Palette.alpha(beacon, 170), Palette.alpha(beacon, 0)}));
                g.fill(new Ellipse2D.Double(px - gr, py - gr, 2 * gr, 2 * gr));
            }
            default -> {
            }
        }
    }

    // --------------------------------------------------------------- labels

    private void drawJunctionTags(Graphics2D g, Simulation s) {
        g.setFont(Palette.font(Font.BOLD, (float) Math.max(9, Math.min(13, 4.2 * z))));
        FontMetrics fm = g.getFontMetrics();
        for (Intersection j : s.getNetwork().getIntersections()) {
            double x = j.getX() + RoadNetwork.PLOT_INSET + 2;
            double y = j.getY() - RoadNetwork.PLOT_INSET - 2;
            float px = (float) sx(x, y);
            float py = (float) sy(x, y, 0);
            String text = j.getCode();
            int w = fm.stringWidth(text) + 10;
            int h = fm.getHeight();
            g.setColor(new Color(24, 34, 61, 200));
            g.fill(new RoundRectangle2D.Double(px - w / 2.0, py - h / 2.0, w, h, h, h));
            g.setColor(Color.WHITE);
            g.drawString(text, px - fm.stringWidth(text) / 2f, py + fm.getAscent() / 2f - 1);
        }
    }

    private void drawLabels(Graphics2D g) {
        g.setFont(Palette.font(Font.BOLD, 12));
        FontMetrics fm = g.getFontMetrics();
        for (Label l : scenery.labels) {
            float px = (float) sx(l.x, l.y);
            float py = (float) sy(l.x, l.y, l.z);
            int w = fm.stringWidth(l.text) + 26;
            int h = 22;
            g.setColor(new Color(0, 0, 0, 30));
            g.fill(new RoundRectangle2D.Double(px - w / 2.0 + 1, py - h / 2.0 + 2, w, h, h, h));
            g.setColor(new Color(255, 255, 255, 235));
            g.fill(new RoundRectangle2D.Double(px - w / 2.0, py - h / 2.0, w, h, h, h));
            g.setColor(l.accent);
            g.fill(new Ellipse2D.Double(px - w / 2.0 + 8, py - 4, 8, 8));
            g.setColor(Palette.TEXT);
            g.drawString(l.text, px - w / 2f + 20, py + fm.getAscent() / 2f - 2);
        }
        // road names near the front edges of the map
        g.setFont(Palette.font(Font.BOLD, 11));
        fm = g.getFontMetrics();
        for (int i = 0; i < 3; i++) {
            double c = RoadNetwork.coord(i);
            roadPill(g, fm, RoadNetwork.MAINS[i], sx(c, S - 22), sy(c, S - 22, 0));
            roadPill(g, fm, RoadNetwork.CROSSES[i], sx(S - 22, c), sy(S - 22, c, 0));
        }
    }

    private void roadPill(Graphics2D g, FontMetrics fm, String text, double px, double py) {
        int w = fm.stringWidth(text) + 14;
        int h = 18;
        g.setColor(new Color(24, 34, 61, 215));
        g.fill(new RoundRectangle2D.Double(px - w / 2.0, py - h / 2.0, w, h, h, h));
        g.setColor(Color.WHITE);
        g.drawString(text, (float) (px - fm.stringWidth(text) / 2.0), (float) (py + fm.getAscent() / 2.0 - 2));
    }

    private void drawHud(Graphics2D g, Simulation s) {
        int x = 16;
        int y = 16;
        int w = 300;
        int h = 74;
        g.setColor(new Color(0, 0, 0, 25));
        g.fill(new RoundRectangle2D.Double(x + 1, y + 3, w, h, 16, 16));
        g.setColor(new Color(255, 255, 255, 235));
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 16, 16));
        g.setColor(Palette.ACCENT);
        g.setFont(Palette.font(Font.BOLD, 10));
        g.drawString("BIRD'S-EYE VIEW", x + 14, y + 20);
        g.setColor(Palette.TEXT);
        g.setFont(Palette.font(Font.BOLD, 15));
        g.drawString("Jayanagar 4th Block, Bengaluru", x + 14, y + 40);
        g.setColor(Palette.MUTED);
        g.setFont(Palette.font(Font.PLAIN, 12));
        g.drawString(String.format("Sim %s  ·  %s control  ·  %d vehicles",
                SimClock.format(s.getClock().now()), s.getControllerMode().getLabel(), s.getStats().getActive()),
                x + 14, y + 60);

        // legend
        int ly = getHeight() - 40;
        int lw = 470;
        g.setColor(new Color(255, 255, 255, 225));
        g.fill(new RoundRectangle2D.Double(16, ly, lw, 26, 13, 13));
        g.setFont(Palette.font(Font.PLAIN, 11));
        int cx = 28;
        cx = legendDot(g, cx, ly + 13, Palette.LIGHT_GREEN, "Go");
        cx = legendDot(g, cx, ly + 13, Palette.LIGHT_YELLOW, "Amber");
        cx = legendDot(g, cx, ly + 13, Palette.LIGHT_RED, "Stop");
        cx += 8;
        for (VehicleType t : VehicleType.values()) {
            cx = legendDot(g, cx, ly + 13, Palette.vehicleMap(t, 1), t.getLabel());
        }

        g.setColor(Palette.MUTED);
        String hint = "Drag to pan  ·  scroll to zoom  ·  double-click to reset";
        g.drawString(hint, getWidth() - g.getFontMetrics().stringWidth(hint) - 16, getHeight() - 22);

        if (!s.isStarted()) {
            String msg = "Press  Start  to run the simulation";
            g.setFont(Palette.font(Font.BOLD, 16));
            FontMetrics fm = g.getFontMetrics();
            int mw = fm.stringWidth(msg) + 40;
            int mx = (getWidth() - mw) / 2;
            int my = 22;
            g.setColor(new Color(24, 34, 61, 220));
            g.fill(new RoundRectangle2D.Double(mx, my, mw, 36, 36, 36));
            g.setColor(Color.WHITE);
            g.drawString(msg, mx + 20, my + 24);
        }
    }

    private int legendDot(Graphics2D g, int x, int cy, Color c, String text) {
        g.setColor(c);
        g.fill(new Ellipse2D.Double(x, cy - 4, 8, 8));
        g.setColor(Palette.shade(c, 0.7));
        g.draw(new Ellipse2D.Double(x, cy - 4, 8, 8));
        g.setColor(Palette.TEXT);
        g.drawString(text, x + 12, cy + 4);
        return x + 18 + g.getFontMetrics().stringWidth(text);
    }
}
