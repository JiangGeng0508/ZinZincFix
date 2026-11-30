// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.flowingfluids;

import com.zinzinc.chorefix.compat.FiniteFluidLevels;
import de.devin.pipesnphysics.engine.boundary.BoundaryColumn;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BoundaryColumn.class, remap = false)
abstract class BoundaryColumnMixin {
    @Shadow private static boolean contested(Level world, BlockPos pos) { throw new AssertionError(); }

    @Inject(method = "drinkableSource", at = @At("HEAD"), cancellable = true)
    private static void zinzincfix$readFiniteLevels(Level world, BlockPos pos, boolean networkSpilled,
            boolean intakeAllowed, CallbackInfoReturnable<FluidStack> callback) {
        if (!world.isLoaded(pos)) return;
        var contents = FiniteFluidLevels.contents(world.getBlockState(pos));
        if (contents.isEmpty()) return;
        callback.setReturnValue(intakeAllowed && !networkSpilled && !contested(world, pos)
                ? contents : FluidStack.EMPTY);
    }
}
