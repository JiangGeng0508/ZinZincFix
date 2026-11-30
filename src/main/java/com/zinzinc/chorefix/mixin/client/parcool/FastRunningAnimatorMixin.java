// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.parcool;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.alrex.parcool.client.animation.impl.FastRunningAnimator", remap = false)
abstract class FastRunningAnimatorMixin {
    @Inject(method = "shouldRemoved", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$removeAirborneAnimation(Player player, @Coerce Object parkourability,
            CallbackInfoReturnable<Boolean> callback) {
        if (!((EntityGroundAccessor) player).zinzincfix$isActuallyOnGround()) callback.setReturnValue(true);
    }
}
