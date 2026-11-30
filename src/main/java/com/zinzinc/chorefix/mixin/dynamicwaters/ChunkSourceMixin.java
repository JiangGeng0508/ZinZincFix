// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.dynamicwaters;

import com.zinzinc.chorefix.compat.DynamicWaterSources;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({LevelChunk.class, ProtoChunk.class})
abstract class ChunkSourceMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void zinzincfix$clearReplacedSource(BlockPos pos, BlockState state, boolean moving,
            CallbackInfoReturnable<BlockState> callback) {
        if (callback.getReturnValue() != null && callback.getReturnValue() != state) {
            DynamicWaterSources.clearIfReplaced((ChunkAccess) (Object) this, pos, state);
        }
    }
}
