// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.afkcinematic;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.ji.afkcinematic.variants.v1_21_1.afk.AFKDetector", remap = false)
public abstract class AfkContextMixin {
    @ModifyExpressionValue(method = "synchronizeContext", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Minecraft;player:Lnet/minecraft/client/player/LocalPlayer;"))
    private static LocalPlayer zinzincfix$requireGameplayInput(LocalPlayer player) {
        // Treat inputless playback as unavailable to AFK, using the mod's own
        // reset/restore lifecycle; do not replace Minecraft's actual player.
        return player != null && player.input == null ? null : player;
    }
}
