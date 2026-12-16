package com.example.client.mixin;

import com.example.client.TestModClient;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Avatar.class)
public class AvatarMixin {
    @Inject(method = "getMainArm", at = @At("HEAD"), cancellable = true)
    private void pvpOverlay$getMainArm(CallbackInfoReturnable<HumanoidArm> cir) {
        HumanoidArm override = TestModClient.getRenderMainHandOverride((Avatar) (Object) this);
        if (override != null) {
            cir.setReturnValue(override);
        }
    }
}
