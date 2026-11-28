// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.parcool;

import com.zinzinc.chorefix.client.CarryOnParkourCompat;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.alrex.parcool.common.handlers.PlayerDamageHandler", remap = false)
abstract class PlayerDamageHandlerMixin {
    @Inject(method = "onFall", at = @At("HEAD"), cancellable = true)
    private static void zinzincfix$skipParCoolLanding(LivingFallEvent event, CallbackInfo callback) {
        if (event.getEntity() instanceof Player player && CarryOnParkourCompat.isCarrying(player)) callback.cancel();
    }

    @Inject(method = "onAttack", at = @At("HEAD"), cancellable = true)
    private static void zinzincfix$skipDodgeProtection(LivingIncomingDamageEvent event, CallbackInfo callback) {
        if (event.getEntity() instanceof Player player && CarryOnParkourCompat.isCarrying(player)) callback.cancel();
    }
}
