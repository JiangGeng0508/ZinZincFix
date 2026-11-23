package com.zinzinc.chorefix.mixin.client.oreganized;

import com.zinzinc.chorefix.compat.OreganizedAnimationCompat;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "strm.touchnmotion.compat.BodyClaims", remap = false)
public abstract class TouchNMotionBodyClaimsMixin {
    @Inject(method = "arms", at = @At("HEAD"), cancellable = true)
    private static void zinzincfix$reservePushingArms(UUID uuid, CallbackInfoReturnable<Boolean> cir) {
        if (OreganizedAnimationCompat.isPushing(uuid)) cir.setReturnValue(true);
    }
}
