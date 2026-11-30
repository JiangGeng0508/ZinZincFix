// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.hosesmoke;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("hose_flowing_smoke")
@PrefixGameTestTemplate(false)
public final class FlowingWaterEnclosureChecks {
    @GameTest(template = "empty")
    public static void leavesWaterEdgesOpen(GameTestHelper helper) throws ReflectiveOperationException {
        var level = helper.getLevel();
        ChunkAccess chunk = level.getChunk(helper.absolutePos(BlockPos.ZERO));
        ChunkPos chunkPos = chunk.getPos();
        BlockPos upper = new BlockPos(chunkPos.getMinBlockX() + 8, level.getSeaLevel() + 1, chunkPos.getMinBlockZ() + 8);
        BlockPos lower = upper.below(10);
        for (BlockPos source : new BlockPos[] {upper, lower}) {
            chunk.setBlockState(source, Blocks.WATER.defaultBlockState(), false);
            chunk.setBlockState(source.east(), Blocks.WATER.defaultBlockState(), false);
            chunk.setBlockState(source.below(), Blocks.AIR.defaultBlockState(), false);
            chunk.setBlockState(source.north(), Blocks.AIR.defaultBlockState(), false);
        }

        Class.forName("traben.flowing_fluids.PlugWaterFeature")
                .getMethod("processChunk", LevelAccessor.class, ChunkPos.class, ChunkAccess.class)
                .invoke(null, level, chunkPos, chunk);
        for (BlockPos source : new BlockPos[] {upper, lower}) {
            helper.assertTrue(chunk.getBlockState(source).getFluidState().isSource(), "the water source should remain");
            helper.assertTrue(chunk.getBlockState(source.below()).isAir(), "the bottom should stay open");
            helper.assertTrue(chunk.getBlockState(source.north()).isAir(), "the side should stay open");
        }
        helper.succeed();
    }
}
