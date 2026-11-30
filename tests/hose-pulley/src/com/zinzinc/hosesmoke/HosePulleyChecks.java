// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.hosesmoke;

import com.simibubi.create.content.fluids.hosePulley.HosePulleyBlockEntity;
import com.simibubi.create.content.fluids.hosePulley.HosePulleyFluidHandler;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import de.devin.pipesnphysics.engine.boundary.FluidCaps;
import de.devin.pipesnphysics.engine.boundary.OpenEndPipes;
import de.devin.pipesnphysics.engine.graph.GraphBuilder;
import de.devin.pipesnphysics.engine.store.PipeStore;
import de.devin.pipesnphysics.gametest.blocks.HosePulleyTests;
import java.util.Objects;
import net.createmod.catnip.animation.LerpedFloat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@Mod("hose_smoke")
@GameTestHolder("hose_smoke")
@PrefixGameTestTemplate(false)
public final class HosePulleyChecks {
    static final BlockPos LEFT = new BlockPos(2, 6, 3);
    static final BlockPos RIGHT = new BlockPos(10, 6, 3);
    static final BlockPos PUMP = new BlockPos(6, 6, 3);

    @GameTest(template = "empty", timeoutTicks = 1800)
    public static void reversesBetweenTwoHoses(GameTestHelper helper) {
        buildCircuit(helper, Fluids.WATER);
        helper.runAfterDelay(420, () -> {
            var forward = read(helper);
            helper.assertTrue(forward.left() == 0 && forward.right() >= 4 && forward.rightOutput(),
                    "forward transfer should drain the left pond: " + forward);
            reverseAndReturn(helper, forward);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 1800)
    public static void reversesWhileBothPondsContainWater(GameTestHelper helper) {
        buildCircuit(helper, Fluids.WATER);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        countSources(helper, RIGHT.below(3)) >= 2 && countSources(helper, LEFT.below(3)) > 0,
                        "pump must transfer water while the original pond is still wet"))
                .thenExecute(() -> reverseAndReturn(helper, read(helper)));
    }

    @GameTest(template = "pump_into_pulley", timeoutTicks = 300)
    public static void protectsSingleSupplyPulley(GameTestHelper helper) {
        HosePulleyTests.pumpMayNotDumpIntoASupplyPulley(helper);
    }

    @GameTest(template = "pump_into_pulley", timeoutTicks = 1200)
    public static void preservesSingleOutputPulleyAcrossReload(GameTestHelper helper) {
        HosePulleyTests.outputPulleyKeepsItsRoleAcrossAReload(helper);
    }

    static void buildCircuit(GameTestHelper helper, Fluid fluid) {
        helper.getLevel().getGameRules().getRule(GameRules.RULE_WATER_SOURCE_CONVERSION)
                .set(false, helper.getLevel().getServer());
        buildPond(helper, LEFT.below(3), fluid);
        buildPond(helper, RIGHT.below(3), Fluids.EMPTY);
        placeHose(helper, LEFT, Direction.SOUTH);
        placeHose(helper, RIGHT, Direction.NORTH);
        for (int x = LEFT.getX() + 1; x < RIGHT.getX(); x++) {
            helper.setBlock(new BlockPos(x, PUMP.getY(), PUMP.getZ()), create("glass_fluid_pipe")
                    .defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        }
        helper.setBlock(PUMP, create("mechanical_pump").defaultBlockState().setValue(PumpBlock.FACING, Direction.EAST));
        helper.setBlock(PUMP.below(), create("cogwheel").defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        helper.setBlock(PUMP.below().east(), create("creative_motor").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.WEST));
    }

    private static void reverseAndReturn(GameTestHelper helper, Sample forward) {
        helper.setBlock(PUMP, helper.getBlockState(PUMP).setValue(PumpBlock.FACING, Direction.WEST));
        helper.runAfterDelay(420, () -> {
            var reverse = read(helper);
            helper.assertTrue(reverse.right() == 0 && reverse.left() > forward.left(),
                    "reversed pump should drain the right pond and return its water: " + forward + " -> " + reverse);
            helper.setBlock(PUMP, helper.getBlockState(PUMP).setValue(PumpBlock.FACING, Direction.EAST));
            helper.runAfterDelay(420, () -> {
                var forwardAgain = read(helper);
                helper.assertTrue(forwardAgain.right() > reverse.right() && forwardAgain.left() == 0,
                        "the same pipe can switch back a second time: " + reverse + " -> " + forwardAgain);
                helper.succeed();
            });
        });
    }

    private static void buildPond(GameTestHelper helper, BlockPos center, Fluid fluid) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos cell = center.offset(dx, 0, dz);
                helper.setBlock(cell.below(), Blocks.STONE);
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                    helper.setBlock(cell, Blocks.STONE);
                    helper.setBlock(cell.above(), Blocks.STONE);
                } else if (fluid != Fluids.EMPTY) {
                    helper.setBlock(cell, fluid.defaultFluidState().createLegacyBlock());
                }
            }
        }
    }

    static void placeHose(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, create("hose_pulley").defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        try {
            var offset = HosePulleyBlockEntity.class.getDeclaredField("offset");
            offset.setAccessible(true);
            ((LerpedFloat) offset.get(helper.getBlockEntity(pos))).setValue(3);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not lower the test hose", failure);
        }
    }

    private static Sample read(GameTestHelper helper) {
        var level = helper.getLevel();
        int buffer = pulleyBuffer(helper, LEFT) + pulleyBuffer(helper, RIGHT);
        var result = new Sample(countSources(helper, LEFT.below(3)), countSources(helper, RIGHT.below(3)),
                OpenEndPipes.isPulleyOutput(level, helper.absolutePos(RIGHT)), storedInPipes(helper), buffer);
        helper.assertTrue(result.totalMb() == 9000, "all nine buckets must be accounted for: " + result);
        return result;
    }

    static int storedInPipes(GameTestHelper helper) {
        var level = helper.getLevel();
        var graph = GraphBuilder.build(level, helper.absolutePos(PUMP));
        return graph.coverage().stream().map(pos -> PipeStore.at(level, pos))
                .filter(Objects::nonNull).mapToInt(PipeStore.Store::amount).sum();
    }

    static int pulleyBuffer(GameTestHelper helper, BlockPos pos) {
        var handler = (HosePulleyFluidHandler) FluidCaps.at(helper.getLevel(), helper.absolutePos(pos), null);
        return handler.getInternalTank().getFluidAmount();
    }

    private static int countSources(GameTestHelper helper, BlockPos center) {
        int count = 0;
        for (BlockPos cell : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 1, 1))) {
            var fluid = helper.getBlockState(cell).getFluidState();
            if (fluid.isSource()) count++;
        }
        return count;
    }

    private static Block create(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", id));
    }

    private record Sample(int left, int right, boolean rightOutput, int pipeMb, int bufferMb) {
        int totalMb() {
            return (left + right) * 1000 + pipeMb + bufferMb;
        }
    }
}
