package com.example.client.mixin;

import com.example.client.MissAnalysisHooks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftMissAnalysisMixin {
    @Inject(method = "startAttack()Z", at = @At("HEAD"))
    private void pvpOverlay$missStart(CallbackInfoReturnable<Boolean> cir) {
        MissAnalysisHooks.beginClick((Minecraft) (Object) this);
    }

    @Inject(method = "startAttack()Z", at = @At("RETURN"))
    private void pvpOverlay$missEnd(CallbackInfoReturnable<Boolean> cir) {
        MissAnalysisHooks.endClick((Minecraft) (Object) this, cir.getReturnValue());
    }
}
