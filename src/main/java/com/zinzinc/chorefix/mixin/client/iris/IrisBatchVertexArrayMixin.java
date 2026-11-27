// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.iris;

import com.mojang.blaze3d.vertex.BufferUploader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.irisshaders.batchedentityrendering.impl.FullyBufferedMultiBufferSource", remap = false)
abstract class IrisBatchVertexArrayMixin {
    @Inject(method = {"endBatch()V", "endBatchWithType"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/RenderType;draw(Lcom/mojang/blaze3d/vertex/MeshData;)V"),
            require = 0)
    private void zinzincfix$invalidateImmediateBuffer(CallbackInfo callback) {
        // Other world passes can change the GL binding behind BufferUploader's
        // cache, including when adjacent batches use the same vertex format.
        BufferUploader.invalidate();
    }
}
