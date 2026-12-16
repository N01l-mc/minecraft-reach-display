package com.example.client.mixin;

import com.example.client.TestModClient;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin {
    @WrapMethod(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V")
    private void pvpOverlay$extractRenderState(
            Avatar avatar, AvatarRenderState state, float partialTick, Operation<Void> original
    ) {
        TestModClient.withMainHandRenderScope(avatar, () -> original.call(avatar, state, partialTick));
    }
}
