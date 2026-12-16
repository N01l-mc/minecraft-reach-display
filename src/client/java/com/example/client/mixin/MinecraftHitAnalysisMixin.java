package com.example.client.mixin;

import com.example.client.HitAnalysisHooks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftHitAnalysisMixin {
    @Inject(method = "startAttack()Z", at = @At("HEAD"))
    private void pvpOverlay$observeClick(CallbackInfoReturnable<Boolean> cir) {
        HitAnalysisHooks.beginClick((Minecraft) (Object) this);
    }

    @Inject(method = "startAttack()Z", at = @At("RETURN"))
    private void pvpOverlay$finishClick(CallbackInfoReturnable<Boolean> cir) {
        HitAnalysisHooks.endClick((Minecraft) (Object) this, cir.getReturnValue());
    }
}
