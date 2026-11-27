// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.panorama;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "me.slovuka.last_world_panorama.MainHandler", remap = false)
public abstract class PanoramaCaptureMixin {
    @WrapOperation(method = "capturePanorama", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V"))
    private static void zinzincfix$captureTarget(GameRenderer renderer, DeltaTracker delta, Operation<Void> original,
            @Local TextureTarget framebuffer) {
        var client = Minecraft.getInstance();
        var previous = client.getMainRenderTarget();
        var targets = (MinecraftTargetAccessor) client;
        // Iris rebinds the main target even with shaders disabled. Its shader
        // pipeline also uses this target's size and depth/color attachments.
        targets.zinzincfix$setMainRenderTarget(framebuffer);
        try {
            original.call(renderer, delta);
        } finally {
            targets.zinzincfix$setMainRenderTarget(previous);
        }
        // Keep Panorama's readback, saving and outer cleanup unchanged.
    }
}
