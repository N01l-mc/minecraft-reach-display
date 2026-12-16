package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;

/** Read-only observers of the local player's vanilla calls. Never sends or alters packets. */
public final class HitAnalysisHooks {
    private static Player attackPlayer;
    private static HitAnalysis.Kind decision;
    private static float scale = Float.NaN;
    private static boolean clickActive;
    private static boolean clickSwing;
    private static boolean clickAttack;
    private static boolean specialWeapon;
    private static HitResult.Type pick;

    private HitAnalysisHooks() {}

    private static boolean local(Player player) {
        Minecraft client = Minecraft.getInstance();
        return client.isSameThread() && client.player == player;
    }

    public static void beginClick(Minecraft client) {
        if (!client.isSameThread()) return;
        clear();
        if (!TestModClient.isHitAnalysisActive() || client.player == null || client.level == null
                || client.player.isSpectator() || client.screen != null || client.hitResult == null) return;
        clickActive = true;
        pick = client.hitResult.getType();
        var item = client.player.getMainHandItem();
        specialWeapon = item.has(DataComponents.PIERCING_WEAPON) || item.has(DataComponents.KINETIC_WEAPON);
    }

    /** The special vanilla attack is handled independently; do not overwrite it at click return. */
    public static void markSpecialAttackHandled() {
        if (clickActive) clickAttack = true;
    }

    public static void swing(Player player, InteractionHand hand) {
        if (clickActive && hand == InteractionHand.MAIN_HAND && local(player)) clickSwing = true;
    }

    public static void endClick(Minecraft client, boolean vanillaReturn) {
        if (!client.isSameThread()) return;
        if (clickActive && !clickAttack && TestModClient.isHitAnalysisActive()) {
            HitAnalysis.Kind result = HitAnalysis.classifyWithoutPlayerAttack(
                    clickSwing, pick == HitResult.Type.BLOCK, pick == HitResult.Type.MISS,
                    specialWeapon, vanillaReturn);
            if (result != null) TestModClient.recordHitAnalysis(result, Float.NaN);
        }
        clear();
    }

    public static void beginAttack(Player player) {
        if (!local(player) || !TestModClient.isHitAnalysisActive() || player.isSpectator()) return;
        if (clickActive) clickAttack = true;
        attackPlayer = player;
        decision = null;
        scale = Float.NaN;
    }

    public static void captureCooldown(Player player, float value) {
        // Fast path: no logging or computation during unrelated HUD cooldown queries.
        if (attackPlayer != player || !local(player)) return;
        if (!Float.isFinite(scale) && Float.isFinite(value)) scale = value;
    }

    public static void captureDecision(Player player, boolean cooldownPassed,
                                       boolean critical, boolean knockback, boolean sweep) {
        if (attackPlayer != player || !local(player)) return;
        decision = HitAnalysis.classify(cooldownPassed, critical, knockback, sweep);
    }

    public static void endAttack(Player player) {
        if (attackPlayer != player || !local(player)) return;
        HitAnalysis.Kind kind = decision == null ? HitAnalysis.Kind.UNKNOWN : decision;
        float observedScale = scale;
        attackPlayer = null;
        decision = null;
        scale = Float.NaN;
        TestModClient.recordHitAnalysis(kind, observedScale);
    }

    public static void clear() {
        attackPlayer = null;
        decision = null;
        scale = Float.NaN;
        clickActive = false;
        clickSwing = false;
        clickAttack = false;
        specialWeapon = false;
        pick = null;
    }
}
