// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.afkcinematic;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.ji.afkcinematic.variants.v1_21_1.input.GameplayActivityMonitor", remap = false)
public abstract class GameplayActivityMonitorMixin {
    @Shadow private static void reset() { throw new AssertionError(); }

    @Inject(method = "tick(Lnet/minecraft/client/Minecraft;)V", at = @At("HEAD"), cancellable = true)
    private static void zinzincfix$skipInputlessPlayer(Minecraft client, CallbackInfo ci) {
        // Replay cameras are LocalPlayers without vanilla movement input.
        // Reset the original tracker so returning to gameplay rebases normally.
        if (client.player != null && client.player.input == null) {
            reset();
            ci.cancel();
        }
    }
}
