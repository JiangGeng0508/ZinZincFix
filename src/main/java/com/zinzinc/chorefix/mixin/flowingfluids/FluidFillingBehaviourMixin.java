// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.flowingfluids;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.zinzinc.chorefix.compat.FlowingHosePulleyCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.simibubi.create.content.fluids.transfer.FluidFillingBehaviour", remap = false)
abstract class FluidFillingBehaviourMixin {
    @ModifyExpressionValue(method = "getAtPos", at = @At(value = "INVOKE", target = "Ljava/lang/Integer;intValue()I"))
    private int zinzincfix$preserveFiniteFluid(int level, Level world, BlockPos pos, Fluid fluid) {
        // Create's full-bucket deposit must search past partial finite fluid.
        return level != 0 && FlowingHosePulleyCompat.usesFiniteLevels(world.getFluidState(pos).getType()) ? 0 : level;
    }
}
