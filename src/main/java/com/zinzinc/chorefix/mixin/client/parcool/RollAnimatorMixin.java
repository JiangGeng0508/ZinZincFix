// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.parcool;

import com.llamalad7.mixinextras.sugar.Local;
import com.zinzinc.chorefix.client.ParCoolSideRollCamera;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.alrex.parcool.client.animation.impl.RollAnimator", remap = false)
abstract class RollAnimatorMixin {
    @Unique private Quaternionf zinzincfix$inverseStart;

    @Inject(method = "onCameraSetUpLeftRight", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/client/event/ViewportEvent$ComputeCameraAngles;setRoll(F)V"),
            cancellable = true)
    private void zinzincfix$followBody(ViewportEvent.ComputeCameraAngles event, Player player,
            @Coerce Object parkourability, CallbackInfo callback, @Local(ordinal = 0) float phase) {
        // ParCool's easing segments exclude their end point. The model pose at exactly 1 jumps.
        if (phase >= 1.0F) {
            callback.cancel();
            return;
        }
        if (zinzincfix$inverseStart == null) {
            zinzincfix$inverseStart = ParCoolSideRollCamera.captureInverseStart(this, player, parkourability);
        }
        if (zinzincfix$inverseStart != null) {
            ParCoolSideRollCamera.apply(event, this, player, parkourability, zinzincfix$inverseStart);
            callback.cancel();
        }
    }
}
