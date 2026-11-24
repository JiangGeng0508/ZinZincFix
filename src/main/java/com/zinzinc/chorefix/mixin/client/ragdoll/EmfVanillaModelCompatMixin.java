// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.ragdoll;

import com.zinzinc.chorefix.client.EmfRagdollCompat;
import net.minecraft.client.model.EntityModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "dev.leo.sableplayerragdoll.mob.client.EmfVanillaModelCompat", remap = false)
public abstract class EmfVanillaModelCompatMixin {
    @Inject(method = "enter", at = @At("HEAD"), cancellable = true)
    private static void zinzincfix$modernSession(EntityModel<?> model, CallbackInfoReturnable<Object> callback) {
        callback.setReturnValue(EmfRagdollCompat.open(model));
    }
}
