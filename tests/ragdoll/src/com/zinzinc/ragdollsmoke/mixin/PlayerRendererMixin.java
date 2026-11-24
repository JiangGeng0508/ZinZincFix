// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.ragdollsmoke.mixin;

import com.zinzinc.ragdollsmoke.ClientChecks;
import dev.leo.sableplayerragdoll.block.entity.RagdollPartBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "dev.leo.sableplayerragdoll.neoforge.client.RagdollPartBlockEntityRenderer", remap = false)
public abstract class PlayerRendererMixin {
    @Inject(method = "render(Ldev/leo/sableplayerragdoll/block/entity/RagdollPartBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("RETURN"))
    private void ragdollSmoke$render(RagdollPartBlockEntity entity, float partialTick,
            com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers,
            int light, int overlay, CallbackInfo callback) { ClientChecks.playerRendered(); }
}
