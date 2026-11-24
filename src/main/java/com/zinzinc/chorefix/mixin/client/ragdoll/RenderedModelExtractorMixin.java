// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.ragdoll;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zinzinc.chorefix.client.EmfRagdollCompat;
import java.util.Map;
import java.util.List;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.model.EntityModel;

@Mixin(targets = "dev.leo.sableplayerragdoll.mob.model.RenderedModelExtractor", remap = false)
public abstract class RenderedModelExtractorMixin {
    @Inject(method = "declaredFieldParts", at = @At("RETURN"), cancellable = true)
    private static void zinzincfix$vanillaRenderRoots(EntityModel<?> model, CallbackInfoReturnable<List<?>> callback) {
        callback.setReturnValue(EmfRagdollCompat.extractionRoots(model, callback.getReturnValue()));
    }

    @Inject(method = "collectPart", at = @At("HEAD"), cancellable = true)
    private static void zinzincfix$skipEmptyLeaf(String name, String parent, ModelPart part,
            Map<ModelPart, String> names, Map<String, ?> parts, Set<ModelPart> visited,
            PoseStack pose, boolean animated, CallbackInfo callback) {
        if (EmfRagdollCompat.isEmptyLeaf(part)) callback.cancel();
    }
}
