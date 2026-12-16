package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.List;

/** Special weapon measurement only; never installs the extended range on an item or player. */
public final class SpearReachAnalysis {
    private SpearReachAnalysis() {}

    public static boolean reachEnabled() {
        return TestModClient.isOverlayEnabled() && TestModClient.isShowHit();
    }

    private static boolean visibleTarget(LocalPlayer player, Entity target) {
        return target != player && !target.isInvisible() && !target.isInvisibleTo(player)
                && PiercingWeapon.canHitEntity(player, target);
    }

    /** Vanilla piercing ray, with the supplied range only used for this local query. */
    public static Collection<EntityHitResult> contacts(LocalPlayer player, AttackRange range) {
        return ProjectileUtil.getHitEntitiesAlong(player, range,
                target -> visibleTarget(player, target), ClipContext.Block.COLLIDER)
                .<Collection<EntityHitResult>>map(block -> List.of(), hits -> hits);
    }

    private static EntityHitResult nearest(LocalPlayer player, Collection<EntityHitResult> hits) {
        Vec3 eye = player.getEyePosition();
        EntityHitResult best = null;
        double distance = Double.POSITIVE_INFINITY;
        for (EntityHitResult hit : hits) {
            double d = eye.distanceTo(hit.getLocation());
            if (Double.isFinite(d) && d < distance) {
                best = hit;
                distance = d;
            }
        }
        return best;
    }

    public static void recordJabReach(LocalPlayer player, Collection<EntityHitResult> hits) {
        if (!reachEnabled()) return;
        EntityHitResult hit = nearest(player, hits);
        Vec3 eye = player.getEyePosition();
        if (hit != null && clearBlocks(player, eye, hit.getLocation())
                && clearBlocks(player, eye, closestPoint(hit.getEntity().getBoundingBox(), hit.getLocation()))) {
            TestModClient.recordSpecialHitDistance(player, eye.distanceTo(hit.getLocation()));
        }
    }

    /** Charge damage has an actual victim, but arrives later than the contact. */
    public static void recordChargeReach(LocalPlayer player, LivingEntity victim) {
        if (!reachEnabled() || victim == player || victim.isInvisible() || victim.isInvisibleTo(player)) return;
        Vec3 eye = player.getEyePosition();
        // Prefer a current vanilla spear ray contact with the actual victim.
        for (EntityHitResult hit : contacts(player, player.entityAttackRange())) {
            if (hit.getEntity() == victim && clearBlocks(player, eye, hit.getLocation())
                    && clearBlocks(player, eye, closestPoint(victim.getBoundingBox(), hit.getLocation()))) {
                TestModClient.recordSpecialHitDistance(player, eye.distanceTo(hit.getLocation()));
                return;
            }
        }
        // The victim can have moved out of the ray before the damage event arrives.
        // Fall back to the same eye-to-closest-hitbox-point estimate as Taken.
        Vec3 point = closestPoint(victim.getBoundingBox(), eye);
        if (unobscured(player, eye, point, victim)) {
            TestModClient.recordSpecialHitDistance(player, eye.distanceTo(point));
        }
    }

    public static void recordJabMiss(LocalPlayer player, AttackRange actualRange) {
        if (!TestModClient.isMissAnalysisActive()) return;
        var settings = TestModClient.getMissAnalysisSettings();
        double maximum = actualRange.effectiveMaxRange(player);
        double minimum = actualRange.effectiveMinRange(player);
        double limit = MissGeometry.searchLimit(maximum, settings.extraBlocks);
        if (Double.isFinite(minimum) && minimum >= 0 && minimum <= maximum && Double.isFinite(limit)) {
            // The player is the only subject. Put the effective bounds in both
            // survival and creative slots, preserve the weapon hitbox margin.
            AttackRange searchRange = new AttackRange((float) minimum, (float) limit,
                    (float) minimum, (float) limit, actualRange.hitboxMargin(), 1.0F);
            EntityHitResult candidate = nearest(player, contacts(player, searchRange));
            if (candidate != null && candidate.getEntity() instanceof LivingEntity living
                    && eligible(player, living, settings.playersOnly)) {
                Vec3 eye = player.getEyePosition();
                Vec3 point = candidate.getLocation();
                double gap = MissGeometry.distanceGap(eye.distanceTo(point), maximum, limit,
                        Double.POSITIVE_INFINITY);
                if (Double.isFinite(gap) && unobscured(player, eye, point, living)
                        && clearBlocks(player, eye, closestPoint(living.getBoundingBox(), point))) {
                    TestModClient.recordMissAnalysis(gap, false);
                    return;
                }
            }
        }
        if (settings.aimEnabled && aimMiss(player, actualRange, settings)) return;
        if (settings.showNoTarget) TestModClient.recordMissAnalysis(Double.NaN, true);
    }

    private static boolean aimMiss(LocalPlayer player, AttackRange range, MissAnalysisSettings settings) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        Vec3 eye = player.getEyePosition();
        Vec3 direction = player.getViewVector(1.0F).normalize();
        double max = Math.min(range.effectiveMaxRange(player), MissGeometry.MAX_ANALYSIS_DISTANCE);
        double min = range.effectiveMinRange(player);
        double margin = range.hitboxMargin();
        if (!Double.isFinite(max) || !Double.isFinite(min) || min < 0 || max <= min
                || !Double.isFinite(margin) || margin < 0 || direction.lengthSqr() < 0.99) return false;

        Vec3 end = eye.add(direction.scale(max));
        double wall = Math.min(blockDistance(player, eye, end, ClipContext.Block.COLLIDER),
                blockDistance(player, eye, end, ClipContext.Block.OUTLINE));
        double limit = Math.min(max, wall);
        if (limit <= min + MissGeometry.EPSILON) return false;

        Vec3 start = eye.add(direction.scale(min));
        Vec3 visibleEnd = eye.add(direction.scale(limit));
        double length = limit - min;
        double tolerance = settings.aimTolerance();
        var candidates = mc.level.getEntities(player,
                new AABB(start, visibleEnd).inflate(tolerance + margin + 0.001),
                e -> visibleTarget(player, e));

        // If a valid effective hitbox intersects the legal ray, a side miss
        // is not a defensible estimate; leave it unclassified.
        for (Entity entity : candidates) {
            AABB b = entity.getBoundingBox().inflate(margin);
            if (Double.isFinite(MissGeometry.firstIntersection(start.x, start.y, start.z,
                    direction.x, direction.y, direction.z, length,
                    b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ))) return false;
        }

        AimMissGeometry.Closest best = null;
        AABB bestBox = null;
        for (Entity entity : candidates) {
            if (!(entity instanceof LivingEntity living) || !eligible(player, living, settings.playersOnly)) continue;
            AABB b = living.getBoundingBox().inflate(margin);
            var closest = AimMissGeometry.closest(start.x, start.y, start.z, direction.x, direction.y, direction.z,
                    length, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
            if (!AimMissGeometry.eligible(closest, eye.x, eye.y, eye.z, direction.x, direction.y, direction.z,
                    min, max, limit, tolerance)) continue;
            if (best != null && (closest.gap() > best.gap()
                    || (closest.gap() == best.gap() && closest.rayT() >= best.rayT()))) continue;
            Vec3 point = new Vec3(closest.x(), closest.y(), closest.z());
            Vec3 realPoint = closestPoint(living.getBoundingBox(), point);
            if (!unobscured(player, eye, point, living)
                    || !unobscured(player, eye, realPoint, living)) continue;
            best = closest;
            bestBox = b;
        }
        if (best == null) return false;
        double angle = AimMissGeometry.minimumDegrees(eye.x, eye.y, eye.z, direction.x, direction.y, direction.z,
                bestBox.minX, bestBox.minY, bestBox.minZ, bestBox.maxX, bestBox.maxY, bestBox.maxZ);
        // A ray touching only before minimum range is not a useful angular miss.
        if (!Double.isFinite(angle) || angle <= MissGeometry.EPSILON) return false;
        TestModClient.recordAimMiss(best.gap(), angle);
        return true;
    }

    private static boolean eligible(LocalPlayer player, LivingEntity target, boolean playersOnly) {
        return target.isAlive() && !target.isSpectator() && visibleTarget(player, target)
                && (!playersOnly || target instanceof Player);
    }

    private static double blockDistance(LocalPlayer player, Vec3 from, Vec3 to, ClipContext.Block shape) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 0;
        HitResult hit = mc.level.clip(new ClipContext(from, to, shape, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? from.distanceTo(hit.getLocation()) : Double.POSITIVE_INFINITY;
    }

    private static boolean clearBlocks(LocalPlayer player, Vec3 from, Vec3 to) {
        return blockDistance(player, from, to, ClipContext.Block.COLLIDER) == Double.POSITIVE_INFINITY
                && blockDistance(player, from, to, ClipContext.Block.OUTLINE) == Double.POSITIVE_INFINITY;
    }

    private static boolean unobscured(LocalPlayer player, Vec3 eye, Vec3 point, Entity target) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !clearBlocks(player, eye, point)) return false;
        Vec3 ray = point.subtract(eye);
        double length = ray.length();
        if (!Double.isFinite(length)) return false;
        if (length <= MissGeometry.EPSILON) return true;
        Vec3 unit = ray.scale(1.0 / length);
        for (Entity blocker : mc.level.getEntities(player, new AABB(eye, point).inflate(0.001),
                e -> e != target && e.isPickable() && !e.isSpectator())) {
            AABB b = blocker.getBoundingBox();
            double d = MissGeometry.firstIntersection(eye.x, eye.y, eye.z, unit.x, unit.y, unit.z, length,
                    b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
            if (d < length - MissGeometry.EPSILON) return false;
        }
        return true;
    }

    private static Vec3 closestPoint(AABB b, Vec3 p) {
        return new Vec3(Math.max(b.minX, Math.min(b.maxX, p.x)),
                Math.max(b.minY, Math.min(b.maxY, p.y)),
                Math.max(b.minZ, Math.min(b.maxZ, p.z)));
    }
}
