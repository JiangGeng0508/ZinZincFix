// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.uiweathersmoke.mixin;

import com.zinzinc.uiweathersmoke.PanoramaFailures;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class PanoramaFailureMixin {
    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void panorama$failAfterRendering(DeltaTracker delta, CallbackInfo ci) {
        if (!PanoramaFailures.failNextRender) return;
        if (Minecraft.getInstance().getMainRenderTarget().width != 1024)
            throw new AssertionError("Panorama main target must match 1024px capture size");
        PanoramaFailures.failNextRender = false;
        throw new IllegalStateException("Intentional Panorama capture failure after rendering");
    }
}
