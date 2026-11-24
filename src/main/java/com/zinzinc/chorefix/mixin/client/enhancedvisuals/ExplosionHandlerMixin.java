// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.enhancedvisuals;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.zinzinc.chorefix.client.ReplayPlayerIdentity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "team.creative.enhancedvisuals.common.handler.ExplosionHandler", remap = false)
public abstract class ExplosionHandlerMixin {
    @ModifyExpressionValue(method = "onExploded", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/projectile/windcharge/WindCharge;getOwner()Lnet/minecraft/world/entity/Entity;"))
    private Entity zinzincfix$recognizeRecordedOwner(Entity owner, Player player) {
        // Only change the result for this self-wind comparison. The projectile's
        // real owner and EnhancedVisuals' ignoreSelfWindCharge setting stay intact.
        return ReplayPlayerIdentity.isRecordedPlayer(player, owner) ? player : owner;
    }
}
