package com.example.client;

/** Geometry only; all distances are measured along a unit-length ray. */
public final class MissGeometry {
    public static final double EPSILON = 1e-6;
    public static final double MAX_ANALYSIS_DISTANCE = 12.0;
    private MissGeometry() {}

    public static double searchLimit(double range, int extra) {
        if (!Double.isFinite(range) || range < 0 || range >= MAX_ANALYSIS_DISTANCE || extra <= 0)
            return Double.NaN;
        return Math.min(MAX_ANALYSIS_DISTANCE, range + extra);
    }

    /** Slab intersection with a finite ray segment. Infinity means no intersection. */
    public static double firstIntersection(double ox, double oy, double oz,
            double dx, double dy, double dz, double limit,
            double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (!Double.isFinite(limit) || limit < 0) return Double.POSITIVE_INFINITY;
        double enter = 0, exit = limit;
        for (int axis = 0; axis < 3; axis++) {
            double o = switch (axis) { case 0 -> ox; case 1 -> oy; default -> oz; };
            double d = switch (axis) { case 0 -> dx; case 1 -> dy; default -> dz; };
            double lo = switch (axis) { case 0 -> minX; case 1 -> minY; default -> minZ; };
            double hi = switch (axis) { case 0 -> maxX; case 1 -> maxY; default -> maxZ; };
            if (!Double.isFinite(o) || !Double.isFinite(d) || !Double.isFinite(lo)
                    || !Double.isFinite(hi) || lo > hi) return Double.POSITIVE_INFINITY;
            if (Math.abs(d) < 1e-12) {
                if (o < lo || o > hi) return Double.POSITIVE_INFINITY;
                continue;
            }
            double a = (lo - o) / d, b = (hi - o) / d;
            enter = Math.max(enter, Math.min(a,b));
            exit = Math.min(exit, Math.max(a,b));
            if (enter > exit) return Double.POSITIVE_INFINITY;
        }
        return enter;
    }

    /** Positive gap only if the intersection is within search range, strictly before any wall. */
    public static double distanceGap(double intersection, double range, double limit, double wall) {
        if (!Double.isFinite(intersection) || !Double.isFinite(range) || !Double.isFinite(limit)
                || range < 0 || intersection <= range + EPSILON
                || intersection > limit || intersection >= wall - EPSILON || Double.isNaN(wall))
            return Double.NaN;
        return intersection - range;
    }
}
