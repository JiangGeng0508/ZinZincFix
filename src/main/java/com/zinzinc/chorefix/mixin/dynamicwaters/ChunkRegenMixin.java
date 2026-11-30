// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.dynamicwaters;

import com.zinzinc.chorefix.compat.DynamicWaterSources;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.AdamNew.dynamicwaters.ChunkRegen", remap = false)
abstract class ChunkRegenMixin {
    @Inject(method = "place", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/chunk/ProtoChunk;getPostProcessing()[Lit/unimi/dsi/fastutil/shorts/ShortList;"))
    private static void zinzincfix$copySources(ServerLevel level, ProtoChunk proto, LevelChunk chunk,
            CallbackInfoReturnable<Long> callback) {
        DynamicWaterSources.copyRegenerated(proto, chunk);
    }
}
