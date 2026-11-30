// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.compat;

import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public final class FiniteFluidLevels {
    private static final int MB_PER_LEVEL = 125;
    private static final int LEVELS_PER_BLOCK = 8;

    private FiniteFluidLevels() {}

    public static boolean canPlace(Level world, BlockPos pos, FluidStack offered, boolean hose) {
        if (world == null || world.isClientSide() || !world.isLoaded(pos) || offered.isEmpty()
                || !(offered.getFluid() instanceof FlowingFluid)
                || world.dimensionType().ultraWarm() && offered.is(FluidTags.WATER)
                || !FlowingHosePulleyCompat.usesFiniteLevels(offered.getFluid())) return false;
        var config = AllConfigs.server().fluids;
        return hose ? config.fluidFillPlaceFluidSourceBlocks.get() : config.pipesPlaceFluidSourceBlocks.get();
    }

    public static FluidStack contents(BlockState state) {
        FluidState liquid = state.getFluidState();
        if (!(state.getBlock() instanceof LiquidBlock) || !(liquid.getType() instanceof FlowingFluid fluid)) {
            return FluidStack.EMPTY;
        }
        Fluid source = fluid.getSource(false).getType();
        return FlowingHosePulleyCompat.usesFiniteLevels(source)
                ? new FluidStack(source, liquid.getAmount() * MB_PER_LEVEL) : FluidStack.EMPTY;
    }

    public static boolean canFill(BlockState state, FluidStack stack) {
        return state.isAir() || state.getBlock() instanceof LiquidBlock
                && state.getFluidState().getType().isSame(stack.getFluid());
    }

    public static int fill(Level world, BlockPos pos, BlockState state, FluidTank buffer,
            FluidStack offered, FluidAction action) {
        FluidStack stored = buffer.getFluid();
        if (!stored.isEmpty() && !FluidStack.isSameFluidSameComponents(stored, offered)) return 0;
        int levels = state.getFluidState().getAmount();
        int room = (LEVELS_PER_BLOCK - levels) * MB_PER_LEVEL;
        int accepted = Math.clamp(room + buffer.getCapacity() - stored.getAmount(), 0, offered.getAmount());
        if (action.simulate() || accepted == 0) return accepted;

        int total = stored.getAmount() + accepted;
        int placed = Math.min(LEVELS_PER_BLOCK - levels, total / MB_PER_LEVEL);
        if (placed > 0 && !setLevels(world, pos, (FlowingFluid) offered.getFluid(), levels + placed)) return 0;
        buffer.setFluid(offered.copyWithAmount(total - placed * MB_PER_LEVEL));
        return accepted;
    }

    public static FluidStack drain(Level world, BlockPos pos, FluidTank buffer,
            FluidStack liquid, int requested, FluidStack filter, FluidAction action) {
        FluidStack stored = buffer.getFluid();
        FluidStack available = stored.isEmpty() ? liquid : stored;
        if (requested <= 0 || available.isEmpty()
                || filter != null && !FluidStack.isSameFluidSameComponents(available, filter)) return FluidStack.EMPTY;
        int buffered = stored.getAmount();
        if (requested <= buffered || !FluidStack.isSameFluidSameComponents(available, liquid)) {
            int drained = Math.min(requested, buffered);
            if (action.execute() && drained > 0) buffer.setFluid(stored.copyWithAmount(buffered - drained));
            return stored.copyWithAmount(drained);
        }

        int availableLevels = liquid.getAmount() / MB_PER_LEVEL;
        int levels = Math.min(availableLevels, Math.ceilDiv(requested - buffered, MB_PER_LEVEL));
        int drained = Math.min(requested, buffered + levels * MB_PER_LEVEL);
        if (action.execute()) {
            if (!setLevels(world, pos, (FlowingFluid) liquid.getFluid(), availableLevels - levels)) return FluidStack.EMPTY;
            buffer.setFluid(available.copyWithAmount(buffered + levels * MB_PER_LEVEL - drained));
        }
        return available.copyWithAmount(drained);
    }

    private static boolean setLevels(Level world, BlockPos pos, FlowingFluid fluid, int levels) {
        BlockState changed = switch (levels) {
            case 0 -> Blocks.AIR.defaultBlockState();
            case LEVELS_PER_BLOCK -> fluid.getSource(false).createLegacyBlock();
            default -> fluid.getFlowing(levels, false).createLegacyBlock();
        };
        return world.setBlock(pos, changed, Block.UPDATE_ALL);
    }
}
