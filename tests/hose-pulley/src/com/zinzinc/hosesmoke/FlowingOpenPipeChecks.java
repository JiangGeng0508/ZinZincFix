// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.hosesmoke;

import com.simibubi.create.content.fluids.pump.PumpBlock;
import de.devin.pipesnphysics.engine.boundary.OpenEndPipes;
import de.devin.pipesnphysics.engine.graph.GraphBuilder;
import de.devin.pipesnphysics.engine.store.PipeStore;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("hose_flowing_smoke")
@PrefixGameTestTemplate(false)
public final class FlowingOpenPipeChecks {
    private static final BlockPos MOUTH = new BlockPos(4, 5, 3);

    @GameTest(template = "empty")
    public static void pipeMouthMeasuresPartialFluid(GameTestHelper helper) {
        encloseMouth(helper);
        helper.setBlock(MOUTH, Fluids.FLOWING_WATER.getFlowing(3, false).createLegacyBlock());
        var handler = OpenEndPipes.handler(helper.getLevel(), helper.absolutePos(MOUTH), Direction.EAST);

        helper.assertTrue(handler.drain(new FluidStack(Fluids.LAVA, 375), FluidAction.EXECUTE).isEmpty(),
                "a lava filter must never remove water");
        helper.assertTrue(handler.drain(1000, FluidAction.SIMULATE).getAmount() == 375, "simulation measures three levels");
        expectLevels(helper, 3);
        helper.assertTrue(handler.drain(126, FluidAction.EXECUTE).getAmount() == 126, "an uneven withdrawal sends only its requested amount");
        expectLevels(helper, 1);
        helper.assertTrue(handler.getFluidInTank(0).getAmount() == 124, "the unused part of a level stays in the pipe");
        helper.assertTrue(handler.drain(1000, FluidAction.EXECUTE).getAmount() == 249, "the final level and buffer are recoverable");
        expectLevels(helper, 0);

        var water = new FluidStack(Fluids.WATER, 300);
        helper.assertTrue(handler.fill(water, FluidAction.SIMULATE) == 300, "simulation accepts a partial fill");
        expectLevels(helper, 0);
        helper.assertTrue(handler.fill(water, FluidAction.EXECUTE) == 300, "two levels can leave the pipe without a full bucket");
        expectLevels(helper, 2);
        helper.assertTrue(handler.fill(water.copyWithAmount(75), FluidAction.EXECUTE) == 75, "the next fill can use its remainder");
        expectLevels(helper, 3);
        helper.assertTrue(handler.getFluidInTank(0).isEmpty(), "all 375 mB were placed");
        helper.assertBlockPresent(Blocks.STONE, MOUTH.below());
        helper.setBlock(MOUTH, Blocks.STONE);
        helper.assertTrue(handler.fill(water, FluidAction.EXECUTE) == 0, "a blocked mouth accepts no fluid");
        helper.assertBlockPresent(Blocks.STONE, MOUTH);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void pumpMovesShallowWater(GameTestHelper helper) {
        verifyPumping(helper, Fluids.WATER);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void pumpMovesShallowLava(GameTestHelper helper) {
        verifyPumping(helper, Fluids.LAVA);
    }

    private static void verifyPumping(GameTestHelper helper, FlowingFluid fluid) {
        encloseMouth(helper);
        helper.setBlock(MOUTH, fluid.getFlowing(7, false).createLegacyBlock());
        BlockPos pump = MOUTH.east(2);
        BlockPos outlet = MOUTH.east(4);
        helper.setBlock(MOUTH.east(), create("glass_fluid_pipe").defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        helper.setBlock(pump, create("mechanical_pump").defaultBlockState().setValue(PumpBlock.FACING, Direction.EAST));
        helper.setBlock(pump.east(), create("glass_fluid_pipe").defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        helper.setBlock(pump.below(), create("cogwheel").defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        helper.setBlock(pump.below().east(), create("creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
        helper.setBlock(outlet.below(), Blocks.STONE);
        helper.setBlock(outlet.north(), Blocks.STONE);
        helper.setBlock(outlet.south(), Blocks.STONE);
        helper.setBlock(outlet.east(), Blocks.STONE);
        helper.succeedWhen(() -> {
            var output = helper.getBlockState(outlet).getFluidState();
            helper.assertTrue(output.getType().isSame(fluid) && output.getAmount() > 0 && output.getAmount() < 8,
                    "a live pump must move shallow fluid through both mouths");
            helper.assertBlockPresent(Blocks.STONE, MOUTH.below());
            helper.assertBlockPresent(Blocks.STONE, outlet.below());
            var level = helper.getLevel();
            var graph = GraphBuilder.build(level, helper.absolutePos(pump));
            int inPipes = graph.coverage().stream().map(pos -> PipeStore.at(level, pos))
                    .filter(Objects::nonNull).mapToInt(PipeStore.Store::amount).sum();
            int buffered = OpenEndPipes.handler(level, helper.absolutePos(MOUTH), Direction.EAST).getFluidInTank(0).getAmount()
                    + OpenEndPipes.handler(level, helper.absolutePos(outlet), Direction.WEST).getFluidInTank(0).getAmount();
            int inWorld = 125 * (output.getAmount() + helper.getBlockState(MOUTH).getFluidState().getAmount());
            helper.assertTrue(inWorld + inPipes + buffered == 875, "all seven levels must be accounted for");
        });
    }

    private static void encloseMouth(GameTestHelper helper) {
        helper.setBlock(MOUTH.below(), Blocks.STONE);
        helper.setBlock(MOUTH.north(), Blocks.STONE);
        helper.setBlock(MOUTH.south(), Blocks.STONE);
        helper.setBlock(MOUTH.west(), Blocks.STONE);
    }

    private static void expectLevels(GameTestHelper helper, int levels) {
        helper.assertTrue(helper.getBlockState(MOUTH).getFluidState().getAmount() == levels, "expected " + levels + " levels");
    }

    private static Block create(String name) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", name));
    }
}
