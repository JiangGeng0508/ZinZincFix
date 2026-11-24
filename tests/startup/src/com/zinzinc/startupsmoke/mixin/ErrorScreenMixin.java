// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.startupsmoke.mixin;

import com.zinzinc.startupsmoke.StartupSmoke;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.gui.LoadingErrorScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LoadingErrorScreen.class)
public abstract class ErrorScreenMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void startupSmoke$rendered(GuiGraphics graphics, int x, int y, float tick, CallbackInfo ci) {
        StartupSmoke.errorFrames++;
    }
}
