// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.replaymod;

import com.zinzinc.chorefix.client.ReplayRecordingTracker;
import com.zinzinc.chorefix.client.ReplayPauseButtons;
import java.lang.ref.WeakReference;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.replaymod.recording.gui.GuiRecordingControls", remap = false)
public abstract class GuiRecordingControlsMixin {
    @Unique
    private List<WeakReference<ReplayPauseButtons.RecordingButton>> zinzincfix$buttons;

    @Inject(method = "injectIntoIngameMenu", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$attachToMenu(Screen screen, Collection<AbstractWidget> widgets, CallbackInfo ci) {
        if (!(screen instanceof PauseScreen) || widgets.isEmpty()) return;
        zinzincfix$buttons = ReplayPauseButtons.attach(this, screen, widgets);
        ci.cancel();
    }

    @Inject(method = "updateState", at = @At("RETURN"))
    private void zinzincfix$updateNativeButtons(CallbackInfo ci) {
        ReplayPauseButtons.refresh(zinzincfix$buttons);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void zinzincfix$rememberInitialState(@Coerce Object core, @Coerce Object listener,
                                                boolean autoStart, CallbackInfo ci) {
        ((ReplayRecordingTracker) listener).zinzincfix$setAutoRecording(autoStart);
    }
}
