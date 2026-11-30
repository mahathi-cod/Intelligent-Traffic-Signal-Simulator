package com.jayanagar.traffic.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A stylised street grid of Jayanagar 4th Block, Bengaluru:
 * three Mains (north-south) crossed by three Crosses (east-west), giving
 * nine signalised four-way junctions. Distances are in metres.
 */
public class RoadNetwork {
    public static final double BLOCK = 130;
    public static final double MARGIN = 95;
    public static final double SIZE = 2 * MARGIN + 2 * BLOCK;
    public static final double ROAD_HALF = 7;
    public static final double SIDEWALK = 4.5;
    public static final double PLOT_INSET = ROAD_HALF + SIDEWALK;

    public static final String[] MAINS = {"9th Main", "11th Main", "13th Main"};
    public static final String[] CROSSES = {"27th Cross", "30th Cross", "33rd Cross"};

    private final Intersection[][] grid = new Intersection[3][3];
    private final List<Intersection> intersections = new ArrayList<>();
    private final List<Road> roads = new ArrayList<>();
    private final List<Lane> lanes = new ArrayList<>();
    private final List<Lane> entryLanes = new ArrayList<>();
    private final List<Block> blocks = new ArrayList<>();

    public RoadNetwork() {
        buildJunctions();
        buildRoads();
        buildBlocks();
    }

    /** x of Main {@code i} or y of Cross {@code i}. */
    public static double coord(int i) {
        return MARGIN + i * BLOCK;
    }

    private void buildJunctions() {
        int id = 0;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                Intersection j = new Intersection(id++, r, c, MAINS[c], CROSSES[r],
                        coord(c), coord(r), r == 1 && c == 1);
                grid[r][c] = j;
                intersections.add(j);
            }
        }
    }

    private void buildRoads() {
        double[] stops = {0, coord(0), coord(1), coord(2), SIZE};
        for (int c = 0; c < 3; c++) {
            Road road = new Road(MAINS[c], true, coord(c));
            roads.add(road);
            Intersection[] nodes = {null, grid[0][c], grid[1][c], grid[2][c], null};
            for (int k = 0; k < 4; k++) {
                link(road, coord(c), stops[k], coord(c), stops[k + 1], nodes[k], nodes[k + 1]);
            }
        }
        for (int r = 0; r < 3; r++) {
            Road road = new Road(CROSSES[r], false, coord(r));
            roads.add(road);
            Intersection[] nodes = {null, grid[r][0], grid[r][1], grid[r][2], null};
            for (int k = 0; k < 4; k++) {
                link(road, stops[k], coord(r), stops[k + 1], coord(r), nodes[k], nodes[k + 1]);
            }
        }
    }

    /** Creates the two opposite lanes of one road segment. */
    private void link(Road road, double x1, double y1, double x2, double y2, Intersection a, Intersection b) {
        Direction fwd = x2 > x1 ? Direction.EAST : x2 < x1 ? Direction.WEST : y2 > y1 ? Direction.SOUTH : Direction.NORTH;
        double len = Math.abs(x2 - x1) + Math.abs(y2 - y1);
        register(road, new Lane(road, fwd, x1, y1, len, a, b));
        register(road, new Lane(road, fwd.opposite(), x2, y2, len, b, a));
    }

    private void register(Road road, Lane lane) {
        lanes.add(lane);
        road.addLane(lane);
        if (lane.getFrom() != null) {
            lane.getFrom().addOutgoing(lane);
        } else {
            entryLanes.add(lane);
        }
        if (lane.getTo() != null) {
            lane.getTo().addIncoming(lane);
        }
    }

    private void buildBlocks() {
        double[] bounds = {0, coord(0), coord(1), coord(2), SIZE};
        for (int bj = 0; bj < 4; bj++) {
            for (int bi = 0; bi < 4; bi++) {
                double x0 = bi == 0 ? 4 : bounds[bi] + PLOT_INSET;
                double x1 = bi == 3 ? SIZE - 4 : bounds[bi + 1] - PLOT_INSET;
                double y0 = bj == 0 ? 4 : bounds[bj] + PLOT_INSET;
                double y1 = bj == 3 ? SIZE - 4 : bounds[bj + 1] - PLOT_INSET;
                BlockKind kind = BlockKind.RESIDENTIAL;
                String name = null;
                if (bi == 2 && bj == 1) {
                    kind = BlockKind.COMPLEX;
                    name = "4th Block Shopping Complex";
                } else if (bi == 1 && bj == 2) {
                    kind = BlockKind.PARK;
                    name = "Jayanagar 4th Block Park";
                } else if (bi == 2 && bj == 2) {
                    kind = BlockKind.BUS_STAND;
                    name = "BMTC Bus Stand";
                } else if (bi == 1 && bj == 1) {
                    kind = BlockKind.COMMERCIAL;
                    name = "11th Main Market";
                } else if (bi == 0 && bj == 2) {
                    kind = BlockKind.TEMPLE;
                    name = "Sri Ganesha Temple";
                } else if (bi == 3 && bj == 1 || bi == 1 && bj == 0) {
                    kind = BlockKind.COMMERCIAL;
                }
                blocks.add(new Block(bi, bj, x0, y0, x1, y1, kind, name));
            }
        }
    }

    public Intersection getIntersection(int row, int col) {
        return grid[row][col];
    }

    public List<Intersection> getIntersections() {
        return Collections.unmodifiableList(intersections);
    }

    public List<Road> getRoads() {
        return Collections.unmodifiableList(roads);
    }

    public List<Lane> getLanes() {
        return Collections.unmodifiableList(lanes);
    }

    public List<Lane> getEntryLanes() {
        return Collections.unmodifiableList(entryLanes);
    }

    public List<Block> getBlocks() {
        return Collections.unmodifiableList(blocks);
    }

    public void clearTraffic() {
        for (Lane lane : lanes) {
            lane.clear();
        }
    }
}
