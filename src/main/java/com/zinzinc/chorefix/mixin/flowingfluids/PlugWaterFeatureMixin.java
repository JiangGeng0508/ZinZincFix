// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.flowingfluids;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "traben.flowing_fluids.PlugWaterFeature", remap = false)
abstract class PlugWaterFeatureMixin {
    @Inject(method = "processChunk", at = @At("HEAD"), cancellable = true)
    private static void zinzincfix$skipWaterEnclosure(CallbackInfo callback) {
        callback.cancel();
    }
}
