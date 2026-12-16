package com.example.client.mixin;

import com.example.client.HitAnalysisHooks;
import com.example.client.SpearAnalysisHooks;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public class LocalPlayerHitAnalysisMixin {
    @Unique
    private boolean pvpOverlay$alreadyUsingItem;

    @Inject(method = "startUsingItem(Lnet/minecraft/world/InteractionHand;)V", at = @At("HEAD"))
    private void pvpOverlay$beforeUse(InteractionHand hand, CallbackInfo ci) {
        pvpOverlay$alreadyUsingItem = ((LocalPlayer) (Object) this).isUsingItem();
    }

    @Inject(method = "startUsingItem(Lnet/minecraft/world/InteractionHand;)V", at = @At("RETURN"))
    private void pvpOverlay$afterUse(InteractionHand hand, CallbackInfo ci) {
        SpearAnalysisHooks.chargeStarted((LocalPlayer) (Object) this, hand, pvpOverlay$alreadyUsingItem);
    }

    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;)V", at = @At("HEAD"))
    private void pvpOverlay$observeSwing(InteractionHand hand, CallbackInfo ci) {
        HitAnalysisHooks.swing((LocalPlayer) (Object) this, hand);
    }
}
