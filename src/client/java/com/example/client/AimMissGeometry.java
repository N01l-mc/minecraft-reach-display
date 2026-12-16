package com.example.client;

import java.util.Arrays;

/** Exact minimum Euclidean distance of a finite unit-direction segment to an AABB. */
public final class AimMissGeometry {
    private AimMissGeometry() {}

    public record Closest(double gap, double rayT, double x, double y, double z) {}

    public static Closest closest(double ox, double oy, double oz, double dx, double dy, double dz,
                                  double limit, double minX, double minY, double minZ,
                                  double maxX, double maxY, double maxZ) {
        if (!Double.isFinite(limit) || limit <= 0) return null;
        double[] o = {ox, oy, oz}, d = {dx, dy, dz};
        double[] lo = {minX, minY, minZ}, hi = {maxX, maxY, maxZ};
        double[] cuts = new double[8];
        cuts[0] = 0;
        cuts[1] = limit;
        int n = 2;
        for (int i = 0; i < 3; i++) {
            if (!Double.isFinite(o[i]) || !Double.isFinite(d[i]) || !Double.isFinite(lo[i])
                    || !Double.isFinite(hi[i]) || lo[i] > hi[i]) return null;
            if (Math.abs(d[i]) < 1e-12) continue;
            double a = (lo[i] - o[i]) / d[i], b = (hi[i] - o[i]) / d[i];
            if (a > 0 && a < limit) cuts[n++] = a;
            if (b > 0 && b < limit) cuts[n++] = b;
        }
        Arrays.sort(cuts, 0, n);
        double best = Double.POSITIVE_INFINITY, bestT = 0;
        // Between consecutive face crossings the squared distance is a quadratic.
        // Its minimum is the clamped stationary point; for a flat interval use its start.
        for (int k = 1; k < n; k++) {
            double a = cuts[k-1], b = cuts[k];
            if (b <= a) continue;
            double mid = a + (b-a)*0.5;
            double numerator = 0, denominator = 0;
            for (int i = 0; i < 3; i++) {
                double p = o[i] + d[i]*mid;
                if (p < lo[i] || p > hi[i]) {
                    double bound = p < lo[i] ? lo[i] : hi[i];
                    numerator += d[i] * (bound-o[i]);
                    denominator += d[i] * d[i];
                }
            }
            double t = denominator > 0 ? clamp(numerator/denominator, a, b) : a;
            double x=ox+dx*t, y=oy+dy*t, z=oz+dz*t;
            double ex=x-clamp(x,minX,maxX), ey=y-clamp(y,minY,maxY), ez=z-clamp(z,minZ,maxZ);
            double squared=ex*ex + ey*ey + ez*ez;
            if (squared < best || (squared == best && t < bestT)) {
                best = squared;
                bestT = t;
            }
        }
        if (!Double.isFinite(best)) return null;
        return new Closest(Math.sqrt(best), bestT,
                clamp(ox+dx*bestT,minX,maxX), clamp(oy+dy*bestT,minY,maxY), clamp(oz+dz*bestT,minZ,maxZ));
    }

    /** Reject distance-only, rearward, out-of-range or blocked-depth cases. */
    public static boolean eligible(Closest c, double ox, double oy, double oz,
                                   double dx, double dy, double dz, double minRange,
                                   double range, double limit, double tolerance) {
        if (c == null || !Double.isFinite(minRange) || !Double.isFinite(range)
                || !Double.isFinite(limit) || !Double.isFinite(tolerance)
                || c.gap() <= MissGeometry.EPSILON || c.gap() > tolerance) return false;
        double x=c.x()-ox, y=c.y()-oy, z=c.z()-oz;
        double projection=x*dx+y*dy+z*dz;
        double distanceSquared=x*x+y*y+z*z;
        return projection > MissGeometry.EPSILON && projection <= limit + MissGeometry.EPSILON
                && distanceSquared <= range*range && distanceSquared >= minRange*minRange;
    }

    /**
     * Smallest unsigned angle between the view direction and any ray meeting the AABB.
     * This is a geometric measurement of the already selected target, not a second
     * target search. No direction or correction vector is returned.
     */
    public static double minimumDegrees(double ox, double oy, double oz, double dx, double dy, double dz,
                                        double minX, double minY, double minZ,
                                        double maxX, double maxY, double maxZ) {
        double[] lo = {minX-ox, minY-oy, minZ-oz};
        double[] hi = {maxX-ox, maxY-oy, maxZ-oz};
        double length = Math.hypot(Math.hypot(dx, dy), dz);
        if (!Double.isFinite(length) || length <= 0) return Double.NaN;
        double[] d = {dx/length, dy/length, dz/length};
        for (int i=0; i<3; i++)
            if (!Double.isFinite(lo[i]) || !Double.isFinite(hi[i]) || lo[i]>hi[i]) return Double.NaN;
        double limit = Math.hypot(Math.hypot(Math.max(Math.abs(lo[0]),Math.abs(hi[0])),
                Math.max(Math.abs(lo[1]),Math.abs(hi[1]))),Math.max(Math.abs(lo[2]),Math.abs(hi[2])));
        if (!Double.isFinite(limit)) return Double.NaN;
        if (Double.isFinite(MissGeometry.firstIntersection(0,0,0,d[0],d[1],d[2],limit,
                lo[0],lo[1],lo[2],hi[0],hi[1],hi[2]))) return 0.0;

        // A nonzero minimum is on an edge or corner. For an edge p(u),
        // maximize (d·p)/|p|. Its only possible interior stationary
        // point is u = d_axis * |p_fixed|² / (d_fixed·p_fixed).
        double best = Double.POSITIVE_INFINITY;
        double[] q = new double[3];
        for (int axis=0; axis<3; axis++) {
            int j=(axis+1)%3, k=(axis+2)%3;
            for (int a=0; a<2; a++) for (int b=0; b<2; b++) {
                q[j]=a==0?lo[j]:hi[j]; q[k]=b==0?lo[k]:hi[k];
                q[axis]=lo[axis];
                best=Math.min(best, angle(d,q));
                q[axis]=hi[axis];
                best=Math.min(best, angle(d,q));
                double fixedDot=d[j]*q[j]+d[k]*q[k];
                if (fixedDot!=0) {
                    double u=d[axis]*(q[j]*q[j]+q[k]*q[k])/fixedDot;
                    if (u>lo[axis] && u<hi[axis]) {
                        q[axis]=u;
                        best=Math.min(best,angle(d,q));
                    }
                }
            }
        }
        return Double.isFinite(best)?Math.toDegrees(best):Double.NaN;
    }

    private static double angle(double[] d,double[] q) {
        if (q[0]==0 && q[1]==0 && q[2]==0) return Double.POSITIVE_INFINITY;
        double dot=d[0]*q[0]+d[1]*q[1]+d[2]*q[2];
        double x=d[1]*q[2]-d[2]*q[1], y=d[2]*q[0]-d[0]*q[2], z=d[0]*q[1]-d[1]*q[0];
        return Math.atan2(Math.hypot(Math.hypot(x,y),z),dot);
    }

    private static double clamp(double x,double min,double max) {
        return Math.max(min, Math.min(max,x));
    }
}
