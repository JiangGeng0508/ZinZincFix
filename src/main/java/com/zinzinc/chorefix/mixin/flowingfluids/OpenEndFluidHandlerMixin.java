// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.flowingfluids;

import com.simibubi.create.content.fluids.OpenEndedPipe;
import com.zinzinc.chorefix.compat.FiniteFluidLevels;
import com.zinzinc.chorefix.compat.FlowingHosePulleyCompat;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.simibubi.create.content.fluids.OpenEndedPipe$OpenEndFluidHandler", remap = false)
abstract class OpenEndFluidHandlerMixin extends FluidTank {
    @Shadow @Final private OpenEndedPipe this$0;

    protected OpenEndFluidHandlerMixin(int capacity) {
        super(capacity);
    }

    @Inject(method = "fill", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$fillLevels(FluidStack offered, FluidAction action, CallbackInfoReturnable<Integer> callback) {
        var world = this$0.getWorld();
        var pos = this$0.getOutputPos();
        if (!FiniteFluidLevels.canPlace(world, pos, offered, false)
                || FlowingHosePulleyCompat.hasProjectedPipeMouth(world, pos)) return;
        var state = world.getBlockState(pos);
        if (!FiniteFluidLevels.canFill(state, offered) || state.getFluidState().isSource()) return;
        int accepted = FiniteFluidLevels.fill(world, pos, state, this, offered, action);
        if (action.execute() && accepted > 0) ((OpenEndedPipeAccessor) this$0).zinzincfix$setPulling(false);
        callback.setReturnValue(accepted);
    }

    @Inject(method = "drainInner", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$drainLevels(int requested, FluidStack filter, FluidAction action,
            CallbackInfoReturnable<FluidStack> callback) {
        var world = this$0.getWorld();
        var pos = this$0.getOutputPos();
        if (world == null || world.isClientSide() || !world.isLoaded(pos)) return;
        var liquid = FiniteFluidLevels.contents(world.getBlockState(pos));
        if (liquid.isEmpty()) return;
        var drained = FiniteFluidLevels.drain(world, pos, this, liquid, requested, filter, action);
        if (action.execute() && !drained.isEmpty()) ((OpenEndedPipeAccessor) this$0).zinzincfix$setPulling(true);
        callback.setReturnValue(drained);
    }
}
