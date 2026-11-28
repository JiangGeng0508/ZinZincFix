// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.parcool;

import com.llamalad7.mixinextras.sugar.Local;
import com.zinzinc.chorefix.client.CarryOnParkourCompat;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.alrex.parcool.common.action.impl.BreakfallReady", remap = false)
abstract class BreakfallReadyMixin {
    // A landing notification can arrive after Carry On has synchronized the pickup.
    @Inject(method = "startBreakfall", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$skipBreakfall(CallbackInfo callback, @Local(argsOnly = true) Player player) {
        if (CarryOnParkourCompat.isCarrying(player)) callback.cancel();
    }
}
