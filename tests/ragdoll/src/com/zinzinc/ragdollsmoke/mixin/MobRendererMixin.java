// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.ragdollsmoke.mixin;

import com.zinzinc.ragdollsmoke.ClientChecks;
import dev.leo.sableplayerragdoll.mob.block.entity.MobRagdollPartBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "dev.leo.sableplayerragdoll.mob.client.MobRagdollPartBlockEntityRenderer", remap = false)
public abstract class MobRendererMixin {
    @Inject(method = "render(Ldev/leo/sableplayerragdoll/mob/block/entity/MobRagdollPartBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("RETURN"))
    private void ragdollSmoke$render(MobRagdollPartBlockEntity entity, float partialTick,
            com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers,
            int light, int overlay, CallbackInfo callback) { ClientChecks.mobRendered(entity); }

    @Inject(method = "renderReplay", at = @At("RETURN"))
    private void ragdollSmoke$replay(MobRagdollPartBlockEntity entity, float partialTick,
            com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers,
            int light, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValue()) ClientChecks.mobReplayRendered(entity);
    }
}
