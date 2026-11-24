// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.ragdoll;

import com.zinzinc.chorefix.client.EmfRagdollCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "dev.leo.sableplayerragdoll.mob.client.EmfVanillaModelCompat$Session", remap = false)
public abstract class EmfVanillaSessionMixin {
    @Inject(method = "close", at = @At("RETURN"))
    private void zinzincfix$restoreState(CallbackInfo callback) { EmfRagdollCompat.close(this); }
}
