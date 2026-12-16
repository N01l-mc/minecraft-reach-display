package com.example.client.mixin;

import com.example.client.MissAnalysisHooks;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public class LocalPlayerMissAnalysisMixin {
    @Inject(method = "raycastHitResult(FLnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/HitResult;", at = @At("RETURN"))
    private void pvpOverlay$observePick(float partialTick, Entity camera, CallbackInfoReturnable<HitResult> cir) {
        MissAnalysisHooks.observePick((LocalPlayer) (Object) this, partialTick, camera, cir.getReturnValue());
    }

    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;)V", at = @At("HEAD"))
    private void pvpOverlay$observeMissSwing(InteractionHand hand, CallbackInfo ci) {
        MissAnalysisHooks.observeSwing((LocalPlayer) (Object) this, hand);
    }
}
