package com.example.client.mixin;

import com.example.client.SpearAnalysisHooks;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.item.component.PiercingWeapon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeSpearMixin {
    @Inject(method = "piercingAttack(Lnet/minecraft/world/item/component/PiercingWeapon;)V", at = @At("HEAD"))
    private void pvpOverlay$observeJab(PiercingWeapon weapon, CallbackInfo ci) {
        SpearAnalysisHooks.jab();
    }
}
