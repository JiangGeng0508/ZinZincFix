// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.ragdoll;

import com.zinzinc.chorefix.client.EmfRagdollCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "traben.entity_model_features.models.parts.EMFModelPartRoot", remap = false)
public abstract class EmfModelPartRootMixin {
    @Inject(method = {"oneTimeRunnable", "doVariantCheck"}, at = @At("HEAD"), cancellable = true)
    private void zinzincfix$preserveScopedSkeleton(CallbackInfo callback) {
        if (EmfRagdollCompat.isScopedRoot(this)) callback.cancel();
    }
}
