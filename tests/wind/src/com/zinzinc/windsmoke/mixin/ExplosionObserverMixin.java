// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.windsmoke.mixin;

import com.zinzinc.windsmoke.WindSmoke;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import team.creative.enhancedvisuals.common.handler.ExplosionHandler;

@Mixin(value = ExplosionHandler.class, remap = false)
public abstract class ExplosionObserverMixin {
    @Inject(method = "onExploded", at = @At("HEAD"))
    private void windSmoke$observe(Player player, Vec3 pos, float size, Explosion.BlockInteraction interaction,
            Entity source, Class<?> sourceClass, CallbackInfo ci) {
        WindSmoke.explosion(player, source, sourceClass);
    }
}
