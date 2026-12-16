package com.example.client.mixin;

import com.example.client.HitAnalysisHooks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class PlayerHitAnalysisMixin {
    @Inject(method = "attack(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"))
    private void pvpOverlay$beginAnalysis(Entity target, CallbackInfo ci) {
        HitAnalysisHooks.beginAttack((Player) (Object) this);
    }

    @Inject(method = "getAttackStrengthScale(F)F", at = @At("RETURN"))
    private void pvpOverlay$observeCooldown(float partialTick, CallbackInfoReturnable<Float> cir) {
        HitAnalysisHooks.captureCooldown((Player) (Object) this, cir.getReturnValue());
    }

    @Inject(method = "isSweepAttack(ZZZ)Z", at = @At("RETURN"))
    private void pvpOverlay$observeDecision(boolean cooldownPassed, boolean criticalHit,
                                             boolean knockback, CallbackInfoReturnable<Boolean> cir) {
        HitAnalysisHooks.captureDecision((Player) (Object) this,
                cooldownPassed, criticalHit, knockback, cir.getReturnValue());
    }

    @Inject(method = "attack(Lnet/minecraft/world/entity/Entity;)V", at = @At("RETURN"))
    private void pvpOverlay$finishAnalysis(Entity target, CallbackInfo ci) {
        HitAnalysisHooks.endAttack((Player) (Object) this);
    }
}
