// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.parcool;

import com.llamalad7.mixinextras.sugar.Local;
import com.zinzinc.chorefix.client.CarryOnParkourCompat;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.alrex.parcool.common.action.impl.ChargeJump", remap = false)
abstract class ChargeJumpMixin {
    @Shadow private int chargeTick;
    @Shadow private int lastChargeTick;
    @Shadow private boolean started;

    // Bounce recharge and the launch impulse can run outside TryToStart.
    @Inject(method = {"onJump", "onLand"}, at = @At("HEAD"), cancellable = true)
    private void zinzincfix$skipChargedJump(CallbackInfo callback, @Local(argsOnly = true) Player player) {
        if (CarryOnParkourCompat.isCarrying(player)) {
            chargeTick = 0;
            lastChargeTick = 0;
            started = false;
            callback.cancel();
        }
    }
}
