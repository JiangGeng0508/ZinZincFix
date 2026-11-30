// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.hosesmoke;

import static com.zinzinc.hosesmoke.HosePulleyChecks.LEFT;
import static com.zinzinc.hosesmoke.HosePulleyChecks.PUMP;
import static com.zinzinc.hosesmoke.HosePulleyChecks.RIGHT;

import com.simibubi.create.content.fluids.pump.PumpBlock;
import de.devin.pipesnphysics.engine.boundary.FluidCaps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("hose_flowing_smoke")
@PrefixGameTestTemplate(false)
public final class FlowingHosePulleyChecks {
    private static final BlockPos HOSE = new BlockPos(4, 6, 4);
    private static final BlockPos TIP = HOSE.below(3);

    @GameTest(template = "empty")
    public static void waterFillConservesFluidAndFloor(GameTestHelper helper) {
        verifyFill(helper, Fluids.WATER);
    }

    @GameTest(template = "empty")
    public static void lavaFillConservesFluidAndFloor(GameTestHelper helper) {
        verifyFill(helper, Fluids.LAVA);
    }

    @GameTest(template = "empty", timeoutTicks = 1000)
    public static void reversesFiniteWater(GameTestHelper helper) {
        verifyReversal(helper, Fluids.WATER);
    }

    @GameTest(template = "empty", timeoutTicks = 1000)
    public static void reversesFiniteLava(GameTestHelper helper) {
        verifyReversal(helper, Fluids.LAVA);
    }

    private static void verifyReversal(GameTestHelper helper, Fluid fluid) {
        helper.getLevel().getGameRules().getRule(GameRules.RULE_RANDOMTICKING)
                .set(0, helper.getLevel().getServer());
        HosePulleyChecks.buildCircuit(helper, fluid);
        helper.runAfterDelay(420, () -> {
            int forward = pondAmount(helper, RIGHT);
            checkCircuit(helper);
            helper.assertTrue(forward >= 1000, "the pump must deposit finite fluid into the right pond");
            helper.setBlock(PUMP, helper.getBlockState(PUMP).setValue(PumpBlock.FACING, Direction.WEST));
            helper.runAfterDelay(420, () -> {
                checkCircuit(helper);
                helper.assertTrue(pondAmount(helper, RIGHT) < forward && pondAmount(helper, LEFT) >= 1000,
                        "reversed pump must return the fluid to the left pond");
                helper.succeed();
            });
        });
    }

    private static void checkCircuit(GameTestHelper helper) {
        helper.assertBlockPresent(Blocks.STONE, LEFT.below(4));
        helper.assertBlockPresent(Blocks.STONE, RIGHT.below(4));
        int left = pondAmount(helper, LEFT);
        int right = pondAmount(helper, RIGHT);
        int buffered = HosePulleyChecks.pulleyBuffer(helper, LEFT) + HosePulleyChecks.pulleyBuffer(helper, RIGHT);
        int piped = HosePulleyChecks.storedInPipes(helper);
        helper.assertTrue(left + right + buffered + piped == 9000, "nine buckets total, mB by location: "
                + left + ", " + right + ", " + buffered + ", " + piped);
    }

    private static int pondAmount(GameTestHelper helper, BlockPos pos) {
        BlockPos tip = pos.below(3);
        int levels = 0;
        for (BlockPos cell : BlockPos.betweenClosed(tip.offset(-1, 0, -1), tip.offset(1, 1, 1))) {
            levels += helper.getBlockState(cell).getFluidState().getAmount();
        }
        return levels * 125;
    }

    private static void verifyFill(GameTestHelper helper, Fluid fluid) {
        helper.setBlock(TIP.below(), Blocks.STONE);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(TIP.relative(side), Blocks.STONE);
        }
        HosePulleyChecks.placeHose(helper, HOSE, Direction.NORTH);
        helper.runAfterDelay(3, () -> {
            var handler = FluidCaps.at(helper.getLevel(), helper.absolutePos(HOSE), null);
            var bucket = new FluidStack(fluid, 1000);
            for (int probe = 0; probe < 3; probe++) {
                helper.assertTrue(handler.fill(bucket, FluidAction.SIMULATE) == 1000, "one bucket fits");
                helper.assertBlockPresent(Blocks.STONE, TIP.below());
                helper.assertBlockPresent(Blocks.AIR, TIP);
            }
            helper.assertTrue(handler.fill(bucket, FluidAction.EXECUTE) == 1000, "one bucket accepted");
            helper.assertBlockPresent(Blocks.STONE, TIP.below());
            var placed = helper.getBlockState(TIP).getFluidState();
            helper.assertTrue(placed.isSource() && placed.getType() == fluid, "one source placed at hose tip");
            helper.assertTrue(handler.drain(bucket, FluidAction.EXECUTE).getAmount() == 1000,
                    "the same bucket can be recovered from the hose tip");
            helper.assertBlockPresent(Blocks.AIR, TIP);
            helper.assertBlockPresent(Blocks.STONE, TIP.below());
            helper.assertTrue(handler.drain(bucket, FluidAction.EXECUTE).isEmpty(), "there is no extra fluid");

            helper.setBlock(TIP, ((FlowingFluid) fluid).getFlowing(1, false).createLegacyBlock());
            helper.assertTrue(handler.fill(bucket.copyWithAmount(131), FluidAction.EXECUTE) == 131,
                    "a sub-bucket fill is accepted");
            helper.assertTrue(helper.getBlockState(TIP).getFluidState().getAmount() == 2,
                    "one level is added to the existing level");
            helper.assertTrue(handler.drain(bucket.copyWithAmount(256), FluidAction.EXECUTE).getAmount() == 256,
                    "draining can use the entire partial block and the buffered fluid");
            helper.assertTrue(handler.drain(bucket, FluidAction.EXECUTE).isEmpty(),
                    "a fully withdrawn buffer must not be paid out twice");
            helper.succeed();
        });
    }
}
