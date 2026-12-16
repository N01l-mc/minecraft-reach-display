package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Observes the vanilla pick and a real swing. Never changes pick, aim, reach or packets. */
public final class MissAnalysisHooks {
    private static HitResult observedPick;
    private static LocalPlayer observedPlayer;
    private static Object observedLevel;
    private static Vec3 observedOrigin, observedDirection;
    private static boolean clickActive, swung;
    private static HitResult clickPick;
    private static Vec3 origin, direction;
    private static double range, minRange;
    private static AimResult preBlockAim;
    private record AimResult(LivingEntity entity, Vec3 point, double gap, double angle) {}

    private MissAnalysisHooks() {}

    public static void observePick(LocalPlayer player, float partialTick, Entity camera, HitResult result) {
        if (!TestModClient.isMissAnalysisActive()) return;
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread() || player != mc.player || camera != player || result == null
                || result.getType() == HitResult.Type.ENTITY || player.isSpectator()) {
            clearPick();
            return;
        }
        // Exactly the interpolated eye/view used for the last vanilla pick.
        observedPick = result;
        observedPlayer = player;
        observedLevel = mc.level;
        observedOrigin = camera.getEyePosition(partialTick);
        observedDirection = camera.getViewVector(partialTick);
    }

    public static void beginClick(Minecraft mc) {
        clearClick();
        if (!TestModClient.isMissAnalysisActive() || mc.player == null || mc.level == null
                || mc.screen != null || mc.player.isSpectator() || mc.hitResult == null) return;
        var item = mc.player.getMainHandItem();
        if (item.has(DataComponents.PIERCING_WEAPON) || item.has(DataComponents.KINETIC_WEAPON)) return;

        clickActive = true;
        clickPick = mc.hitResult;
        // Don't guess another ray when vanilla's exact pick snapshot is unavailable.
        if (clickPick == observedPick && mc.player == observedPlayer && mc.level == observedLevel) {
            origin = observedOrigin;
            direction = observedDirection.normalize();
            var attackRange = mc.player.entityAttackRange();
            range = attackRange.effectiveMaxRange(mc.player);
            minRange = attackRange.effectiveMinRange(mc.player);
            // Mining can remove a block before swing/return. For a BLOCK pick freeze
            // the candidate and verify visibility BEFORE vanilla can change that block.
            if (clickPick.getType() == HitResult.Type.BLOCK && TestModClient.getMissAnalysisSettings().aimEnabled)
                preBlockAim = measureAim(mc);
        }
    }

    public static void observeSwing(LocalPlayer player, InteractionHand hand) {
        if (clickActive && hand == InteractionHand.MAIN_HAND && player == Minecraft.getInstance().player)
            swung = true;
    }

    public static void endClick(Minecraft mc, boolean vanillaReturn) {
        if (!clickActive) return;
        try {
            if (!swung || !TestModClient.isMissAnalysisActive()) return;
            TestModClient.clearMissResult();
            if (vanillaReturn || clickPick.getType() == HitResult.Type.ENTITY || origin == null
                    || direction == null || mc.player == null || mc.level == null
                    || observedPlayer != mc.player || observedLevel != mc.level) return;

            double gap = measure(mc);
            if (Double.isFinite(gap)) TestModClient.recordMissAnalysis(gap, false);
            else {
                AimResult aim = null;
                if (TestModClient.getMissAnalysisSettings().aimEnabled) {
                    aim = clickPick.getType() == HitResult.Type.BLOCK ? preBlockAim : measureAim(mc);
                }
                if (aim != null && eligibleTarget(mc, aim.entity())
                        && unobscured(mc, mc.player.getEyePosition(), aim.point(), aim.entity())) {
                    TestModClient.recordAimMiss(aim.gap(), aim.angle());
                } else if (clickPick.getType() == HitResult.Type.MISS && TestModClient.getMissAnalysisSettings().showNoTarget) {
                    TestModClient.recordMissAnalysis(Double.NaN, true);
                }
            }
            // Ordinary block mining without a visible distance candidate is neutral.
        } finally {
            clearClick();
        }
    }

    private static double measure(Minecraft mc) {
        var settings = TestModClient.getMissAnalysisSettings();
        double limit = MissGeometry.searchLimit(range, settings.extraBlocks);
        if (!Double.isFinite(limit) || direction.lengthSqr() < 0.99) return Double.NaN;
        Vec3 end = origin.add(direction.scale(limit));

        // Conservative occlusion: both selection and physical block shapes.
        double wall = Math.min(blockDistance(mc, end, ClipContext.Block.OUTLINE),
                blockDistance(mc, end, ClipContext.Block.COLLIDER));
        if (clickPick.getType() == HitResult.Type.BLOCK)
            wall = Math.min(wall, origin.distanceTo(clickPick.getLocation()));
        if (wall <= range + MissGeometry.EPSILON) return Double.NaN;
        double visibleLimit = Math.min(limit, wall);
        Vec3 visibleEnd = origin.add(direction.scale(visibleLimit));

        Entity nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        // Broad phase only. Intersections below use the original, uninflated hitboxes.
        for (Entity entity : mc.level.getEntities(mc.player, new AABB(origin, visibleEnd).inflate(0.01),
                e -> e.isPickable() && !e.isSpectator())) {
            AABB b = entity.getBoundingBox();
            double d = MissGeometry.firstIntersection(origin.x, origin.y, origin.z,
                    direction.x, direction.y, direction.z, visibleLimit,
                    b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
            if (d < nearestDistance) {
                nearest = entity;
                nearestDistance = d;
            }
        }

        // A nearer non-eligible entity still obscures entities behind it.
        if (!(nearest instanceof LivingEntity living) || !living.isAlive()
                || living.isInvisibleTo(mc.player) || living.isInvisible()
                || (settings.playersOnly && !(living instanceof Player))) return Double.NaN;

        // Also check current eye -> measured point, to avoid use of a stale ray through a wall
        // after movement or a block change during the vanilla attack.
        Vec3 point = origin.add(direction.scale(nearestDistance));
        Vec3 currentEye = mc.player.getEyePosition();
        if (mc.level.clip(new ClipContext(currentEye, point, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.BLOCK
                || mc.level.clip(new ClipContext(currentEye, point, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.BLOCK) return Double.NaN;
        return MissGeometry.distanceGap(nearestDistance, range, limit, wall);
    }

    /** Near-miss search, only during an attack attempt, never during rendering. */
    private static AimResult measureAim(Minecraft mc) {
        var settings = TestModClient.getMissAnalysisSettings();
        if (!Double.isFinite(range) || !Double.isFinite(minRange) || range <= 0 || range < minRange
                || direction.lengthSqr() < 0.99) return null;
        double limit = Math.min(range, MissGeometry.MAX_ANALYSIS_DISTANCE);
        Vec3 end = origin.add(direction.scale(limit));
        double wall = Math.min(blockDistance(mc, end, ClipContext.Block.OUTLINE),
                blockDistance(mc, end, ClipContext.Block.COLLIDER));
        if (clickPick.getType() == HitResult.Type.BLOCK)
            wall = Math.min(wall, origin.distanceTo(clickPick.getLocation()));
        limit = Math.min(limit, wall);
        if (limit <= MissGeometry.EPSILON) return null;
        double tolerance = settings.aimTolerance();
        Vec3 visibleEnd = origin.add(direction.scale(limit));
        var candidates = mc.level.getEntities(mc.player, new AABB(origin, visibleEnd).inflate(tolerance + 0.001),
                e -> e.isPickable() && !e.isSpectator());

        // If the actual ray already touches a hitbox within this range, a sideways
        // miss cannot be inferred. Distance Miss is handled independently first.
        for (Entity entity : candidates) {
            AABB b = entity.getBoundingBox();
            if (Double.isFinite(MissGeometry.firstIntersection(origin.x, origin.y, origin.z,
                    direction.x, direction.y, direction.z, limit,
                    b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ))) return null;
        }

        AimResult best = null;
        double bestDepth = Double.POSITIVE_INFINITY;
        for (Entity entity : candidates) {
            if (!(entity instanceof LivingEntity living) || !eligibleTarget(mc, living)) continue;
            AABB b = living.getBoundingBox();
            var closest = AimMissGeometry.closest(origin.x, origin.y, origin.z,
                    direction.x, direction.y, direction.z, limit,
                    b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
            if (!AimMissGeometry.eligible(closest, origin.x, origin.y, origin.z,
                    direction.x, direction.y, direction.z, minRange, Math.min(range, MissGeometry.MAX_ANALYSIS_DISTANCE),
                    limit, tolerance)) continue;
            if (best != null && (closest.gap() > best.gap()
                    || (closest.gap() == best.gap() && closest.rayT() >= bestDepth))) continue;

            Vec3 point = new Vec3(closest.x(), closest.y(), closest.z());
            if (!unobscured(mc, origin, point, living)) continue;
            best = new AimResult(living, point, closest.gap(), Double.NaN);
            bestDepth = closest.rayT();
        }
        if (best == null) return null;
        AABB box = best.entity().getBoundingBox();
        double angle = AimMissGeometry.minimumDegrees(origin.x, origin.y, origin.z,
                direction.x, direction.y, direction.z,
                box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
        return new AimResult(best.entity(), best.point(), best.gap(), angle);
    }

    private static boolean eligibleTarget(Minecraft mc, LivingEntity living) {
        return living.isAlive() && !living.isInvisible() && !living.isInvisibleTo(mc.player)
                && living.isPickable() && !living.isSpectator()
                && (!TestModClient.getMissAnalysisSettings().playersOnly || living instanceof Player);
    }

    /** Conservative point visibility, including nearer pickable entities. */
    private static boolean unobscured(Minecraft mc, Vec3 eye, Vec3 point, Entity target) {
        if (mc.level.clip(new ClipContext(eye, point, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.BLOCK
                || mc.level.clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.BLOCK) return false;
        Vec3 ray = point.subtract(eye);
        double length = ray.length();
        if (length <= MissGeometry.EPSILON) return false;
        Vec3 unit = ray.scale(1.0 / length);
        for (Entity blocker : mc.level.getEntities(mc.player, new AABB(eye, point).inflate(0.001),
                e -> e != target && e.isPickable() && !e.isSpectator())) {
            AABB b = blocker.getBoundingBox();
            double d = MissGeometry.firstIntersection(eye.x, eye.y, eye.z,
                    unit.x, unit.y, unit.z, length,
                    b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
            if (d < length - MissGeometry.EPSILON) return false;
        }
        return true;
    }

    private static double blockDistance(Minecraft mc, Vec3 end, ClipContext.Block shape) {
        HitResult hit = mc.level.clip(new ClipContext(origin, end, shape, ClipContext.Fluid.NONE, mc.player));
        return hit.getType() == HitResult.Type.BLOCK ? origin.distanceTo(hit.getLocation()) : Double.POSITIVE_INFINITY;
    }

    private static void clearPick() {
        observedPick = null;
        observedPlayer = null;
        observedLevel = null;
        observedOrigin = observedDirection = null;
    }

    private static void clearClick() {
        clickActive = swung = false;
        clickPick = null;
        origin = direction = null;
        range = minRange = Double.NaN;
        preBlockAim = null;
    }

    public static void clear() {
        clearClick();
        clearPick();
    }
}
