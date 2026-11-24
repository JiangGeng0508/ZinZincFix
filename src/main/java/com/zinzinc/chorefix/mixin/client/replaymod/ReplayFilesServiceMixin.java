// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.replaymod;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.zinzinc.chorefix.client.ReplayRecoveryPopup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "com.replaymod.core.files.ReplayFilesService", remap = false)
public abstract class ReplayFilesServiceMixin {
    @WrapOperation(method = "initialScan", at = @At(value = "INVOKE",
            target = "Lcom/replaymod/core/gui/RestoreReplayGui;display()V"), require = 1, allow = 1)
    private void zinzincfix$showRecoveryPanel(@Coerce Object dialog, Operation<Void> original,
                                             @Coerce Object core) {
        ReplayRecoveryPopup.show(dialog, core);
    }
}
