// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.parcool;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.alrex.parcool.common.action.impl.FastRun", remap = false)
abstract class FastRunMixin {
    @Inject(method = "onWorkingTickInClient", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$startAnimationOnlyOnGround(Player player, @Coerce Object parkourability,
            CallbackInfo callback) {
        if (!((EntityGroundAccessor) player).zinzincfix$isActuallyOnGround()) callback.cancel();
    }
}
