// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.flowingfluids;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.fluids.transfer.FluidDrainingBehaviour;
import com.simibubi.create.content.fluids.transfer.FluidFillingBehaviour;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import com.zinzinc.chorefix.compat.FiniteFluidLevels;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.simibubi.create.content.fluids.hosePulley.HosePulleyFluidHandler",
        remap = false)
abstract class HosePulleyMixin {
    @Shadow private FluidFillingBehaviour filler;
    @Shadow private FluidDrainingBehaviour drainer;
    @Shadow private SmartFluidTank internalTank;
    @Shadow private Supplier<BlockPos> rootPosGetter;
    @Shadow private Supplier<Boolean> predicate;

    @Inject(method = "fill", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$fillLevels(FluidStack offered, FluidAction action, CallbackInfoReturnable<Integer> callback) {
        if (!predicate.get()) return;
        var world = filler.getWorld();
        var pos = rootPosGetter.get();
        if (!FiniteFluidLevels.canPlace(world, pos, offered, true) || filler.isInfinite()) return;

        var state = world.getBlockState(pos);
        if (!FiniteFluidLevels.canFill(state, offered) || state.getFluidState().isSource()) return;
        callback.setReturnValue(FiniteFluidLevels.fill(world, pos, state, internalTank, offered, action));
    }

    @Inject(method = "getFluidInTank", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$exposePartialFluid(int slot, CallbackInfoReturnable<FluidStack> callback) {
        if (slot != 0 || !internalTank.isEmpty() || !predicate.get() || drainer.isInfinite()) return;
        var world = drainer.getWorld();
        var pos = rootPosGetter.get();
        if (world == null || world.isClientSide() || !world.isLoaded(pos)) return;
        var contents = FiniteFluidLevels.contents(world.getBlockState(pos));
        if (!contents.isEmpty()) callback.setReturnValue(contents);
    }

    @Inject(method = "drainInternal", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$drainLevels(int requested, FluidStack filter, FluidAction action,
            CallbackInfoReturnable<FluidStack> callback) {
        if (!predicate.get() || drainer.isInfinite()) return;
        var world = drainer.getWorld();
        var pos = rootPosGetter.get();
        if (world == null || world.isClientSide() || !world.isLoaded(pos)) return;
        var contents = FiniteFluidLevels.contents(world.getBlockState(pos));
        if (!contents.isEmpty()) {
            callback.setReturnValue(FiniteFluidLevels.drain(world, pos, internalTank, contents, requested, filter, action));
        }
    }

    @ModifyExpressionValue(method = "drainInternal", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/FluidStack;isEmpty()Z"),
            slice = @Slice(from = @At(value = "INVOKE", ordinal = 1,
                    target = "Lnet/neoforged/neoforge/fluids/FluidStack;setAmount(I)V"),
                    to = @At(value = "INVOKE", target = "Lcom/simibubi/create/foundation/fluid/SmartFluidTank;setFluid(Lnet/neoforged/neoforge/fluids/FluidStack;)V")))
    private boolean zinzincfix$writeBackEmptyBuffer(boolean empty) {
        // EXECUTE must write back an empty remainder too, or the old buffer can be drained again.
        return false;
    }
}
