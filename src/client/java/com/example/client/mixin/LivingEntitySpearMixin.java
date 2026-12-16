package com.example.client.mixin;

import com.example.client.SpearAnalysisHooks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public class LivingEntitySpearMixin {
    @Inject(method = "handleDamageEvent(Lnet/minecraft/world/damagesource/DamageSource;)V", at = @At("HEAD"))
    private void pvpOverlay$observeSpearDamage(DamageSource source, CallbackInfo ci) {
        SpearAnalysisHooks.chargeDamage((LivingEntity) (Object) this, source);
    }

    @Inject(method = "onKineticHit()V", at = @At("HEAD"))
    private void pvpOverlay$observeChargeContact(CallbackInfo ci) {
        SpearAnalysisHooks.chargeContact((LivingEntity) (Object) this);
    }
}
