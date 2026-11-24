// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.oreganized;

import com.zinzinc.chorefix.compat.OreganizedAnimationCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "fr.madu59.fwa.FancyWorldAnimationsClient", remap = false)
public abstract class FancyWorldAnimationsMixin {
    @Inject(method = "onBlockUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Z)V",
            at = @At("HEAD"), cancellable = true)
    private static void zinzincfix$preservePushAnimation(BlockPos pos, BlockState oldState,
            BlockState newState, boolean propagateChain, CallbackInfo ci) {
        // Pressure/ResetTimer packets must not remove an in-flight door/lever animation.
        // Real state changes, including closing and reversals, still go through FWA.
        if (OreganizedAnimationCompat.isUnchangedPushableUpdate(oldState, newState)) ci.cancel();
    }
}
