// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.enhancedvisuals;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.zinzinc.chorefix.client.PhysicalRainShelter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "team.creative.enhancedvisuals.common.handler.RainHandler", remap = false)
public abstract class RainHandlerMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;isRainingAt(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean zinzincfix$physicalShelter(Level level, BlockPos pos, Operation<Boolean> original) {
        // Retain vanilla exposure and EV's timer reset instead of canceling tick.
        return original.call(level, pos) && PhysicalRainShelter.exposed(level, pos);
    }
}
