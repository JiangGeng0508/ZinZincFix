// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.compat;

import com.zinzinc.chorefix.ZinZincFix;
import java.util.BitSet;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class DynamicWaterSources {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ZinZincFix.MODID);
    private static final Supplier<AttachmentType<BitSet>> SOURCES =
            ATTACHMENTS.register("dynamic_water_sources", () -> AttachmentType.builder(() -> new BitSet())
                    .serialize(new IAttachmentSerializer<LongArrayTag, BitSet>() {
                        @Override
                        public BitSet read(IAttachmentHolder holder, LongArrayTag tag, HolderLookup.Provider registries) {
                            return BitSet.valueOf(tag.getAsLongArray());
                        }

                        @Override
                        public LongArrayTag write(BitSet sources, HolderLookup.Provider registries) {
                            synchronized (sources) {
                                return sources.isEmpty() ? null : new LongArrayTag(sources.toLongArray());
                            }
                        }
                    }).build());

    private DynamicWaterSources() {}

    public static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
    }

    public static boolean isMarked(ChunkAccess chunk, BlockPos pos) {
        if (!chunk.hasAttachments() || !containsPosition(chunk, pos)) return false;
        var sources = chunk.getExistingDataOrNull(SOURCES);
        if (sources == null) return false;
        synchronized (sources) {
            return sources.get(index(chunk, pos)) && isWater(chunk.getBlockState(pos));
        }
    }

    public static BlockState setGeneratedBlock(ChunkAccess chunk, BlockPos pos, BlockState state, boolean moving) {
        BlockState previous = chunk.setBlockState(pos, state, moving);
        if (isWater(state) && state.getFluidState().isSource() && containsPosition(chunk, pos)
                && isWater(chunk.getBlockState(pos))) {
            var sources = chunk.getData(SOURCES);
            synchronized (sources) {
                sources.set(index(chunk, pos));
            }
            chunk.setUnsaved(true);
        }
        return previous;
    }

    public static void clearIfReplaced(ChunkAccess chunk, BlockPos pos, BlockState state) {
        if (!chunk.hasAttachments() || isWater(state) || !containsPosition(chunk, pos)) return;
        var sources = chunk.getExistingDataOrNull(SOURCES);
        if (sources == null) return;
        synchronized (sources) {
            int index = index(chunk, pos);
            if (!sources.get(index)) return;
            sources.clear(index);
        }
        chunk.setUnsaved(true);
    }

    public static void copyRegenerated(ChunkAccess from, ChunkAccess to) {
        var sources = from.getExistingDataOrNull(SOURCES);
        if (sources == null) {
            to.removeData(SOURCES);
        } else {
            synchronized (sources) {
                to.setData(SOURCES, (BitSet) sources.clone());
            }
        }
    }

    private static boolean isWater(BlockState state) {
        return state.getBlock() instanceof LiquidBlock && state.getFluidState().is(FluidTags.WATER);
    }

    private static boolean containsPosition(ChunkAccess chunk, BlockPos pos) {
        return !chunk.isOutsideBuildHeight(pos) && chunk.getPos().equals(new ChunkPos(pos));
    }

    private static int index(ChunkAccess chunk, BlockPos pos) {
        return ((pos.getY() - chunk.getMinBuildHeight()) << 8) | ((pos.getZ() & 15) << 4) | (pos.getX() & 15);
    }
}
