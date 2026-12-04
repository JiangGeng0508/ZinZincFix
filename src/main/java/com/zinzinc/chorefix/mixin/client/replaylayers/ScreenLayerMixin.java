// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.replaylayers;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "de.johni0702.minecraft.gui.container.AbstractGuiScreen$MinecraftGuiScreen", remap = false)
public abstract class ScreenLayerMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target =
            "Lde/johni0702/minecraft/gui/container/AbstractGuiScreen;draw(Lde/johni0702/minecraft/gui/GuiRenderer;Lde/johni0702/minecraft/gui/utils/lwjgl/ReadableDimension;Lde/johni0702/minecraft/gui/RenderInfo;)V"))
    private void zinzincfix$separateLayers(@Coerce Object screen, @Coerce Object renderer,
                                          @Coerce Object size, @Coerce Object info, Operation<Void> original,
                                          @Local(argsOnly = true) GuiGraphics graphics) {
        // jGui mixes immediate textured quads with depth-writing font batches.
        // Underlines have z=0.01, so a later popup at z=0 fails the depth test.
        // Give the existing logical layers distinct depths without moving x/y.
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, ((RenderInfoAccessor) info).zinzincfix$getLayer() * 10.0F);
        try {
            original.call(screen, renderer, size, info);
        } finally {
            graphics.flush();
            graphics.pose().popPose();
        }
    }
}
