package com.jayanagar.traffic.ui;

import com.jayanagar.traffic.model.LightColor;
import com.jayanagar.traffic.model.VehicleType;

import java.awt.Color;
import java.awt.Font;

/** Soft pastel palette for the isometric city, and UI colours. */
public final class Palette {
    private Palette() {
    }

    // city
    public static final Color SKY_TOP = c(0xD7E6F2);
    public static final Color SKY_BOTTOM = c(0xF4F7FA);
    public static final Color GRASS = c(0xBFDFAE);
    public static final Color EARTH = c(0xC9A77E);
    public static final Color PAVEMENT = c(0xEEE9E0);
    public static final Color SIDEWALK = c(0xE0DACE);
    public static final Color KERB = c(0xCFC8BA);
    public static final Color ROAD = c(0x8D97A7);
    public static final Color MARKING = new Color(255, 255, 255, 225);
    public static final Color PARK = c(0xA6D597);
    public static final Color PARK_PATH = c(0xEADFC8);
    public static final Color WATER = c(0x8ECDF0);
    public static final Color TEMPLE_GROUND = c(0xF2E4C4);
    public static final Color BUS_GROUND = c(0xD9DEE6);
    public static final Color COMPLEX_GROUND = c(0xEFE2D6);
    public static final Color GLASS = new Color(0x4F6E92);
    public static final Color TRUNK = c(0x8B6B4A);
    public static final Color POLE = c(0x4A5260);
    public static final Color SIGNAL_HEAD = c(0x262A31);

    public static final Color[] BUILDINGS = {
        c(0xF7C59F), c(0xA8DADC), c(0xF4A6A6), c(0xCDB4DB), c(0xFFE3A3), c(0xB5E2D0), c(0xF9D5E5), c(0xC3D9F5)
    };
    public static final Color[] TREES = {c(0x7BC47F), c(0x5FAE6E), c(0x8DCB7A), c(0x6DBE8B)};

    public static final Color[] CAR_COLORS = {
        c(0xFF6B6B), c(0x4D96FF), c(0xFFD93D), c(0x6BCB77), c(0xF4F4F4), c(0x845EC2), c(0xFF9F45), c(0x2EC4B6), c(0x3D4451)
    };
    public static final Color BUS_BLUE = c(0x2F6FB5);
    public static final Color BUS_GREEN = c(0x3FA36B);
    public static final Color AUTO_BODY = c(0x2E8B57);
    public static final Color AUTO_TOP = c(0xFFD23F);
    public static final Color BIKE = c(0x34495E);
    public static final Color AMBULANCE = c(0xFBFBFB);
    public static final Color AMBULANCE_RED = c(0xE63946);

    public static final Color LIGHT_RED = c(0xFF4D4D);
    public static final Color LIGHT_YELLOW = c(0xFFC93C);
    public static final Color LIGHT_GREEN = c(0x2ECC71);

    // UI chrome
    public static final Color HEADER_A = c(0x18223D);
    public static final Color HEADER_B = c(0x2B3A63);
    public static final Color ACCENT = c(0x4D7CFE);
    public static final Color TEXT = c(0x1F2937);
    public static final Color MUTED = c(0x6B7280);
    public static final Color PANEL = Color.WHITE;
    public static final Color PANEL_ALT = c(0xF4F6FA);
    public static final Color BORDER = c(0xE3E7EE);
    public static final Color OK = c(0x22A060);
    public static final Color WARN = c(0xE8A317);
    public static final Color DANGER = c(0xE5484D);

    public static final String FONT = "Segoe UI";

    public static Font font(int style, float size) {
        return new Font(FONT, style, Math.round(size));
    }

    public static Color c(int rgb) {
        return new Color(rgb);
    }

    public static Color shade(Color c, double f) {
        return new Color(clamp(c.getRed() * f), clamp(c.getGreen() * f), clamp(c.getBlue() * f), c.getAlpha());
    }

    public static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    public static Color mix(Color a, Color b, double t) {
        return new Color(
                clamp(a.getRed() + (b.getRed() - a.getRed()) * t),
                clamp(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                clamp(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    private static int clamp(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }

    public static Color light(LightColor color) {
        return switch (color) {
            case RED -> LIGHT_RED;
            case YELLOW -> LIGHT_YELLOW;
            case GREEN -> LIGHT_GREEN;
        };
    }

    /** Main body colour of a vehicle. */
    public static Color vehicleBody(VehicleType type, int colorIndex) {
        return switch (type) {
            case CAR -> CAR_COLORS[colorIndex % CAR_COLORS.length];
            case BUS -> colorIndex % 3 == 0 ? BUS_GREEN : BUS_BLUE;
            case AUTO -> AUTO_BODY;
            case BIKE -> BIKE;
            case AMBULANCE -> AMBULANCE;
        };
    }

    /** Colour used for a vehicle in the flat map and legend. */
    public static Color vehicleMap(VehicleType type, int colorIndex) {
        return switch (type) {
            case CAR -> CAR_COLORS[colorIndex % CAR_COLORS.length];
            case BUS -> BUS_BLUE;
            case AUTO -> AUTO_TOP;
            case BIKE -> BIKE;
            case AMBULANCE -> AMBULANCE_RED;
        };
    }
}
