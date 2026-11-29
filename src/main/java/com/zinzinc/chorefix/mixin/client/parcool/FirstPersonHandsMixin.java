// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.parcool;

import com.zinzinc.chorefix.client.ParCoolFirstPersonHands;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.alrex.parcool.common.attachment.client.Animation", remap = false)
abstract class FirstPersonHandsMixin {
    @Inject(method = "shouldCancelAnimation", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$skipHandAnimation(Player player, CallbackInfoReturnable<Boolean> callback) {
        // ParCool consults this before applying both active and passive model poses.
        if (ParCoolFirstPersonHands.isRendering(player)) callback.setReturnValue(true);
    }
}
