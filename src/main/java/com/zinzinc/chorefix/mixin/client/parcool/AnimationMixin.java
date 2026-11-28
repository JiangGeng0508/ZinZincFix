// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.parcool;

import com.llamalad7.mixinextras.sugar.Local;
import com.zinzinc.chorefix.client.CarryOnParkourCompat;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.alrex.parcool.common.attachment.client.Animation", remap = false)
abstract class AnimationMixin {
    @Shadow public abstract void removeAnimator();

    @Inject(method = "shouldCancelAnimation", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$yieldToCarryPose(Player player, CallbackInfoReturnable<Boolean> callback) {
        if (CarryOnParkourCompat.isCarrying(player)) {
            removeAnimator();
            callback.setReturnValue(true);
        }
    }

    @Inject(method = "onRenderTick", at = @At("HEAD"))
    private void zinzincfix$discardPreviousAnimation(CallbackInfo callback, @Local(argsOnly = true) Player player) {
        if (CarryOnParkourCompat.isCarrying(player)) removeAnimator();
    }

    @Inject(method = "cameraSetup", at = @At("HEAD"))
    private void zinzincfix$discardPreviousCameraAnimation(CallbackInfo callback, @Local(argsOnly = true) LocalPlayer player) {
        if (CarryOnParkourCompat.isCarrying(player)) removeAnimator();
    }
}
