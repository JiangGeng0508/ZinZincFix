// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.multimine;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MultiPlayerGameMode.class)
public interface MiningProgressAccessor {
    @Accessor("destroyBlockPos")
    BlockPos zinzincfix$miningPos();

    @Accessor("destroyProgress")
    float zinzincfix$getProgress();

    @Accessor("destroyProgress")
    void zinzincfix$setProgress(float progress);
}
