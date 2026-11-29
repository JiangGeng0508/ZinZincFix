// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.parcool;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.zinzinc.chorefix.client.ParCoolFirstPersonHands;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @WrapMethod(method = "renderHandsWithItems")
    private void zinzincfix$scopeHandRendering(float partialTick, PoseStack poseStack,
            MultiBufferSource.BufferSource buffers, LocalPlayer player, int light, Operation<Void> original) {
        ParCoolFirstPersonHands.render(player, () -> original.call(partialTick, poseStack, buffers, player, light));
    }
}
