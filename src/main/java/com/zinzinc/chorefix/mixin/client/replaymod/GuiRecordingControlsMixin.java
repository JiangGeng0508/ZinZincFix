// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.replaymod;

import com.zinzinc.chorefix.client.ReplayRecordingTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.replaymod.recording.gui.GuiRecordingControls", remap = false)
public abstract class GuiRecordingControlsMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void zinzincfix$rememberInitialState(@Coerce Object core, @Coerce Object listener,
                                                boolean autoStart, CallbackInfo ci) {
        ((ReplayRecordingTracker) listener).zinzincfix$setAutoRecording(autoStart);
    }
}
