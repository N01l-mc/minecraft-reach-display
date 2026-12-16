package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;

/**
 * Passive observations of special attacks. A jab uses a local copy of the
 * vanilla ray query, not a server-confirmed result. Charge contact comes
 * from existing vanilla feedback for the local player.
 */
public final class SpearAnalysisHooks {
    private SpearAnalysisHooks() {}

    private static boolean local(LivingEntity entity) {
        Minecraft mc = Minecraft.getInstance();
        return mc.isSameThread() && mc.level != null && mc.player != null
                && entity == mc.player && mc.player.isAlive() && !mc.player.isSpectator();
    }

    private static boolean enabled() {
        return TestModClient.isHitAnalysisActive() || TestModClient.isMissAnalysisActive() || SpearReachAnalysis.reachEnabled();
    }

    /** Called only when vanilla chose the piercing attack path. */
    public static void jab() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !local(player) || mc.screen != null || !enabled()) return;
        if (!player.getMainHandItem().has(DataComponents.PIERCING_WEAPON)) return;

        HitAnalysisHooks.markSpecialAttackHandled();

        boolean hitEnabled = TestModClient.isHitAnalysisActive();
        boolean missEnabled = TestModClient.isMissAnalysisActive();

        // Before vanilla consumes the attack cooldown.
        float charge = hitEnabled ? player.getAttackStrengthScale(0.5F) : Float.NaN;
        var range = player.entityAttackRange();
        var contacts = SpearReachAnalysis.contacts(player, range);
        boolean visibleContact = !contacts.isEmpty();

        if (hitEnabled) {
            TestModClient.recordHitAnalysis(visibleContact
                    ? HitAnalysis.Kind.SPEAR_JAB : HitAnalysis.Kind.SPEAR_JAB_MISS, charge);
        }

        if (visibleContact) SpearReachAnalysis.recordJabReach(player, contacts);
        if (missEnabled) {
            TestModClient.clearMissResult();
            if (!visibleContact) SpearReachAnalysis.recordJabMiss(player, range);
        }
    }

    /**
     * A received spear damage event identifies the victim and attacker, unlike
     * the kinetic feedback event. Only attribute it to charge reach while
     * the local player is actually using a kinetic weapon.
     */
    public static void chargeDamage(LivingEntity victim, DamageSource source) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !local(player) || !SpearReachAnalysis.reachEnabled()
                || victim == player || source.getEntity() != player || source.getDirectEntity() != player
                || !source.is(DamageTypes.SPEAR) || !player.isUsingItem()
                || !player.getUseItem().has(DataComponents.KINETIC_WEAPON)) return;
        SpearReachAnalysis.recordChargeReach(player, victim);
    }

    /** A successful transition into vanilla item use, on either hand. */
    public static void chargeStarted(LocalPlayer player, InteractionHand hand, boolean alreadyUsing) {
        if (alreadyUsing || !local(player) || !enabled()
                || Minecraft.getInstance().screen != null || !player.isUsingItem()
                || player.getUsedItemHand() != hand
                || !player.getUseItem().has(DataComponents.KINETIC_WEAPON)) return;
        if (TestModClient.isHitAnalysisActive()) {
            TestModClient.recordHitAnalysis(HitAnalysis.Kind.SPEAR_CHARGE, Float.NaN);
        }
        if (TestModClient.isMissAnalysisActive()) TestModClient.clearMissResult();
    }

    /** The existing vanilla kinetic-hit feedback; never infer damage amount or victim. */
    public static void chargeContact(LivingEntity entity) {
        if (!local(entity) || !TestModClient.isHitAnalysisActive()) return;
        // A feedback event can arrive just after release, so do not require
        // the player to still be using the same weapon.
        TestModClient.recordHitAnalysis(HitAnalysis.Kind.SPEAR_CHARGE_HIT, Float.NaN);
    }
}
