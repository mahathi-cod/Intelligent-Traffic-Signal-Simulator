package com.jayanagar.traffic.ui;

import com.jayanagar.traffic.model.Block;
import com.jayanagar.traffic.model.RoadNetwork;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Static decoration of the map (buildings, trees, landmarks), generated
 * deterministically from the road network so both views show the same city.
 */
public class CityScenery {

    public static final class Building {
        public final double x0, y0, x1, y1, zBase, height;
        public final Color color, roof;
        public final boolean windows, waterTank;

        Building(double x0, double y0, double x1, double y1, double zBase, double height,
                 Color color, Color roof, boolean windows, boolean waterTank) {
            this.x0 = x0;
            this.y0 = y0;
            this.x1 = x1;
            this.y1 = y1;
            this.zBase = zBase;
            this.height = height;
            this.color = color;
            this.roof = roof;
            this.windows = windows;
            this.waterTank = waterTank;
        }

        public double depth() {
            return (x0 + x1) / 2 + (y0 + y1) / 2 + zBase * 0.01;
        }
    }

    public static final class Tree {
        public final double x, y, r, h;
        public final Color color;

        Tree(double x, double y, double r, double h, Color color) {
            this.x = x;
            this.y = y;
            this.r = r;
            this.h = h;
            this.color = color;
        }
    }

    public static final class Label {
        public final double x, y, z;
        public final String text;
        public final Color accent;

        Label(double x, double y, double z, String text, Color accent) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.text = text;
            this.accent = accent;
        }
    }

    public final List<Building> buildings = new ArrayList<>();
    public final List<Tree> trees = new ArrayList<>();
    public final List<Label> labels = new ArrayList<>();
    /** Ponds as {x, y, radius}. */
    public final List<double[]> ponds = new ArrayList<>();
    public final List<Block> blocks;

    public CityScenery(RoadNetwork network) {
        this.blocks = network.getBlocks();
        for (Block b : blocks) {
            Random r = new Random(1000L + b.bi * 31L + b.bj * 7L);
            switch (b.kind) {
                case PARK -> park(b, r);
                case COMPLEX -> complex(b, r);
                case BUS_STAND -> busStand(b, r);
                case TEMPLE -> temple(b, r);
                case COMMERCIAL -> houses(b, r, true);
                default -> houses(b, r, false);
            }
        }
        streetTrees(new Random(42));
    }

    private void houses(Block b, Random r, boolean commercial) {
        int nx = Math.max(2, (int) Math.round(b.width() / 26));
        int ny = Math.max(2, (int) Math.round(b.height() / 26));
        double cw = b.width() / nx;
        double ch = b.height() / ny;
        for (int i = 0; i < nx; i++) {
            for (int j = 0; j < ny; j++) {
                double x0 = b.x0 + i * cw;
                double y0 = b.y0 + j * ch;
                boolean perimeter = i == 0 || j == 0 || i == nx - 1 || j == ny - 1;
                if (!perimeter || r.nextDouble() < 0.08) {
                    int n = r.nextInt(3);
                    for (int k = 0; k < n; k++) {
                        tree(x0 + 4 + r.nextDouble() * (cw - 8), y0 + 4 + r.nextDouble() * (ch - 8), r);
                    }
                    continue;
                }
                double inset = 2 + r.nextDouble() * 2;
                double h = commercial ? 10 + r.nextDouble() * 14 : 6 + r.nextDouble() * 8;
                Color col = Palette.BUILDINGS[r.nextInt(Palette.BUILDINGS.length)];
                buildings.add(new Building(x0 + inset, y0 + inset, x0 + cw - inset, y0 + ch - inset, 0, h,
                        col, Palette.shade(col, 1.07), true, !commercial && r.nextDouble() < 0.6));
            }
        }
        if (b.name != null) {
            labels.add(new Label(b.centerX(), b.centerY(), 26, b.name, Palette.ACCENT));
        }
    }

    private void park(Block b, Random r) {
        double cx = b.centerX();
        double cy = b.centerY();
        ponds.add(new double[] {cx + 10, cy + 8, 15});
        // small bandstand
        buildings.add(new Building(cx - 30, cy - 28, cx - 22, cy - 20, 0, 4, Palette.c(0xFFF4E0),
                Palette.c(0xE07A5F), false, false));
        for (int i = 0; i < 60; i++) {
            double x = b.x0 + 4 + r.nextDouble() * (b.width() - 8);
            double y = b.y0 + 4 + r.nextDouble() * (b.height() - 8);
            if (Math.hypot(x - cx - 10, y - cy - 8) < 20 || Math.abs(x - cx) < 3 || Math.abs(y - cy) < 3) {
                continue;
            }
            if (x > cx - 34 && x < cx - 18 && y > cy - 32 && y < cy - 16) {
                continue;
            }
            tree(x, y, r);
        }
        labels.add(new Label(cx, cy, 14, b.name, Palette.OK));
    }

    private void complex(Block b, Random r) {
        double mx = b.centerX();
        double my = b.centerY();
        Color[] tones = {Palette.c(0xF7C59F), Palette.c(0xF4A6A6), Palette.c(0xFFE3A3), Palette.c(0xF9D5E5)};
        double pad = 6;
        double[][] cells = {
            {b.x0 + pad, b.y0 + pad, mx - 2, my - 2},
            {mx + 2, b.y0 + pad, b.x1 - pad, my - 2},
            {b.x0 + pad, my + 2, mx - 2, b.y1 - pad},
            {mx + 2, my + 2, b.x1 - pad, b.y1 - pad}
        };
        for (int k = 0; k < cells.length; k++) {
            double[] c = cells[k];
            double h = 16 + r.nextDouble() * 8;
            buildings.add(new Building(c[0], c[1], c[2], c[3], 0, h, tones[k], Palette.shade(tones[k], 1.08), true, false));
        }
        labels.add(new Label(mx, my, 34, b.name, Palette.DANGER));
    }

    private void busStand(Block b, Random r) {
        double cx = b.centerX();
        // three platform canopies, each split into short segments for correct depth sorting
        for (int k = 0; k < 3; k++) {
            double y = b.y0 + 18 + k * 30;
            for (double x = b.x0 + 12; x < b.x1 - 20; x += 22) {
                buildings.add(new Building(x, y, x + 20, y + 6, 4.2, 0.6, Palette.c(0xE9EDF3),
                        Palette.c(0xC9D4E5), false, false));
                buildings.add(new Building(x + 9.6, y + 2.6, x + 10.4, y + 3.4, 0, 4.2, Palette.POLE,
                        Palette.POLE, false, false));
            }
            // parked buses beside each platform
            for (double x = b.x0 + 14; x < b.x1 - 26; x += 26) {
                if (r.nextDouble() < 0.7) {
                    Color col = r.nextBoolean() ? Palette.BUS_BLUE : Palette.BUS_GREEN;
                    buildings.add(new Building(x, y + 9, x + 14, y + 12.4, 0, 3.6, col, Palette.shade(col, 1.15),
                            true, false));
                }
            }
        }
        labels.add(new Label(cx, b.centerY(), 14, b.name, Palette.BUS_BLUE));
    }

    private void temple(Block b, Random r) {
        double cx = b.centerX();
        double cy = b.centerY();
        Color stone = Palette.c(0xF3E3C3);
        Color ochre = Palette.c(0xE9A23B);
        buildings.add(new Building(cx - 13, cy - 13, cx + 13, cy + 13, 0, 4, stone, Palette.shade(stone, 1.05), false, false));
        double[] sizes = {9, 7, 5, 3.4, 1.6};
        double z = 4;
        for (int i = 0; i < sizes.length; i++) {
            double s = sizes[i];
            double h = i == sizes.length - 1 ? 2.5 : 3.2;
            Color col = i == sizes.length - 1 ? Palette.c(0xF2C94C) : Palette.mix(ochre, stone, i * 0.15);
            buildings.add(new Building(cx - s, cy - s, cx + s, cy + s, z, h, col, Palette.shade(col, 1.1), false, false));
            z += h;
        }
        for (int i = 0; i < 24; i++) {
            double x = b.x0 + 4 + r.nextDouble() * (b.width() - 8);
            double y = b.y0 + 4 + r.nextDouble() * (b.height() - 8);
            if (Math.abs(x - cx) < 20 && Math.abs(y - cy) < 20) {
                continue;
            }
            tree(x, y, r);
        }
        labels.add(new Label(cx, cy, z + 6, b.name, ochre));
    }

    private void streetTrees(Random r) {
        double size = RoadNetwork.SIZE;
        double off = RoadNetwork.ROAD_HALF + 2.3;
        for (int i = 0; i < 3; i++) {
            double c = RoadNetwork.coord(i);
            for (double t = 10; t < size - 6; t += 19) {
                if (nearJunction(t)) {
                    continue;
                }
                if (r.nextDouble() < 0.85) {
                    tree(c - off, t, r);
                }
                if (r.nextDouble() < 0.85) {
                    tree(c + off, t + 9, r);
                }
                if (r.nextDouble() < 0.85) {
                    tree(t, c - off, r);
                }
                if (r.nextDouble() < 0.85) {
                    tree(t + 9, c + off, r);
                }
            }
        }
    }

    private static boolean nearJunction(double t) {
        for (int i = 0; i < 3; i++) {
            if (Math.abs(t - RoadNetwork.coord(i)) < 20 || Math.abs(t + 9 - RoadNetwork.coord(i)) < 20) {
                return true;
            }
        }
        return false;
    }

    private void tree(double x, double y, Random r) {
        trees.add(new Tree(x, y, 2.2 + r.nextDouble() * 1.2, 5 + r.nextDouble() * 2.5,
                Palette.TREES[r.nextInt(Palette.TREES.length)]));
    }
}
