package com.example.client.mixin;

import com.example.client.HitAnalysisHooks;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public class LocalPlayerHitAnalysisMixin {
    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;)V", at = @At("HEAD"))
    private void pvpOverlay$observeSwing(InteractionHand hand, CallbackInfo ci) {
        HitAnalysisHooks.swing((LocalPlayer) (Object) this, hand);
    }
}
