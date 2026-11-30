// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.hosesmoke;

import java.lang.reflect.Method;
import java.util.BitSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dynamic_waters_smoke")
@PrefixGameTestTemplate(false)
public final class DynamicWaterSourceChecks {
    @GameTest(template = "empty")
    public static void generatedSourcesKeepTheirOrigin(GameTestHelper helper) throws ReflectiveOperationException {
        var level = helper.getLevel();
        BlockPos generated = helper.absolutePos(new BlockPos(3, 4, 3));
        var proto = new ProtoChunk(new ChunkPos(generated), UpgradeData.EMPTY, level,
                level.registryAccess().registryOrThrow(Registries.BIOME), null);
        carveUnder(proto, generated);
        Method marked = Class.forName("com.zinzinc.chorefix.compat.DynamicWaterSources")
                .getMethod("isMarked", ChunkAccess.class, BlockPos.class);
        helper.assertTrue(proto.getFluidState(generated).isSource() && isMarked(marked, proto, generated),
                "Dynamic Waters' cave writer must mark generated source water");
        helper.assertTrue(!isMarked(marked, proto, generated.above()), "air cannot be marked");

        var promoted = new LevelChunk(level, proto, null);
        helper.assertTrue(isMarked(marked, promoted, generated), "the marker must survive chunk promotion");
        var reloaded = new LevelChunk(level, proto.getPos());
        reloaded.setBlockState(generated, Blocks.WATER.defaultBlockState(), false);
        reloaded.readAttachmentsFromNBT(level.registryAccess(), promoted.writeAttachmentsToNBT(level.registryAccess()));
        helper.assertTrue(isMarked(marked, reloaded, generated), "the marker must survive attachment serialization");
        reloaded.setBlockState(generated, Fluids.FLOWING_WATER.getFlowing(7, false).createLegacyBlock(), false);
        helper.assertTrue(isMarked(marked, reloaded, generated), "a change of water level must retain its origin");
        reloaded.setBlockState(generated, Blocks.AIR.defaultBlockState(), false);
        reloaded.setBlockState(generated, Blocks.WATER.defaultBlockState(), false);
        helper.assertTrue(!isMarked(marked, reloaded, generated), "new water must not inherit a removed source marker");

        BlockPos placed = helper.absolutePos(new BlockPos(6, 4, 3));
        helper.assertTrue(((BucketItem) Items.WATER_BUCKET).emptyContents(null, level, placed, null), "bucket placement succeeds");
        helper.assertTrue(!isMarked(marked, level.getChunk(placed), placed), "a bucket must not create a marker");
        Class.forName("com.AdamNew.dynamicwaters.ChunkRegen");
        helper.succeed();
    }

    private static boolean isMarked(Method marked, ChunkAccess chunk, BlockPos pos) throws ReflectiveOperationException {
        return (boolean) marked.invoke(null, chunk, pos);
    }

    private static void carveUnder(ProtoChunk chunk, BlockPos source) throws ReflectiveOperationException {
        var manager = Class.forName("com.AdamNew.dynamicwaters.HydrologyManager");
        var carvingType = Class.forName(manager.getName() + "$RiverCarving");
        var carving = carvingType.getConstructor().newInstance();
        carvingType.getField("underBed").setInt(carving, source.getY() - 1);
        carvingType.getField("underWater").setInt(carving, source.getY());
        carvingType.getField("underRoof").setInt(carving, source.getY() + 1);
        manager.getMethod("carveUnder", ChunkAccess.class, int.class, int.class, carvingType, BitSet.class, int.class)
                .invoke(null, chunk, source.getX(), source.getZ(), carving, null, chunk.getMinBuildHeight());
    }
}
