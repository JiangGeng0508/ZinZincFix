// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.replaymod;

import com.zinzinc.chorefix.client.ReplayRecordingState;
import com.zinzinc.chorefix.client.ReplayRecordingTracker;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Path;

@Pseudo
@Mixin(targets = "com.replaymod.recording.packet.PacketListener", remap = false)
public abstract class PacketListenerMixin implements ReplayRecordingTracker {
    @Shadow @Final private Path outputPath;

    @Override
    public void zinzincfix$setAutoRecording(boolean autoStart) {
        ReplayRecordingState.initialize(outputPath, autoStart);
    }

    @Inject(method = "addMarker(Ljava/lang/String;I)V", at = @At("HEAD"))
    private void zinzincfix$rememberRecordingStarted(String name, int timestamp, CallbackInfo ci) {
        // Start/resume closes the cut. Persist BEFORE Replay queues its marker
        // write, so a forced exit immediately after Start still offers recovery.
        if ("_RM_END_CUT".equals(name)) ReplayRecordingState.started(outputPath);
    }
}
