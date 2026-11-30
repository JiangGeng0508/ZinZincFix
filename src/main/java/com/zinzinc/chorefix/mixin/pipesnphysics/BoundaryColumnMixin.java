// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.pipesnphysics;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.zinzinc.chorefix.compat.pipesnphysics.HosePulleyDirection;
import de.devin.pipesnphysics.engine.boundary.BoundaryColumn;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BoundaryColumn.class, remap = false)
abstract class BoundaryColumnMixin {
    @WrapOperation(method = "resolveHosePulley", at = @At(value = "INVOKE", target =
            "Lde/devin/pipesnphysics/engine/boundary/OpenEndPipes;isPulleyOutput(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"))
    private static boolean zinzincfix$useCurrentDirection(Level level, BlockPos pos, Operation<Boolean> original) {
        return HosePulleyDirection.isOutput(level, pos, () -> original.call(level, pos));
    }
}
