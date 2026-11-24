// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.replaymod;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.zinzinc.chorefix.client.ReplayRecoveryPopup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "com.replaymod.core.gui.GuiBackgroundProcesses$Element", remap = false)
public abstract class RecoveryPanelRenderMixin {
    @WrapMethod(method = "draw")
    private void zinzincfix$drawAboveMenu(@Coerce Object renderer, @Coerce Object size,
                                        @Coerce Object info, Operation<Void> original) {
        var graphics = ReplayRecoveryPopup.beginDraw(this, renderer);
        try {
            original.call(renderer, size, info);
        } finally {
            if (graphics != null) graphics.pose().popPose();
        }
    }
}
