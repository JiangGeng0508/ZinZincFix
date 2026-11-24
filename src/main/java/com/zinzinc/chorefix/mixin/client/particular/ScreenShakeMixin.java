// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.particular;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.leclowndu93150.particular.utils.ScreenShake", remap = false)
public abstract class ScreenShakeMixin {
    @Shadow private static float yawOffset;
    @Shadow private static float pitchOffset;
    @Shadow public static void clear() { throw new AssertionError(); }

    @Inject(method = {"onSound", "update"}, at = @At("HEAD"), cancellable = true)
    private static void zinzincfix$waitForCommonConfig(CallbackInfo ci) {
        if (!ParticularConfigAccessor.zinzincfix$getCommonSpec().isLoaded()) {
            // Discard effects from a previous config attachment as well as offsets.
            clear();
            yawOffset = 0;
            pitchOffset = 0;
            ci.cancel();
        }
    }
}
