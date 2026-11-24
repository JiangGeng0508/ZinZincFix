// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.treesmoke;

import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.gui.SodiumOptions;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockOcclusionCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

final class SodiumChecks {
    private static final BlockOcclusionCache CACHE = new BlockOcclusionCache();
    static void fancy() { SodiumClientMod.options().quality.leavesQuality = SodiumOptions.LeavesQuality.FANCY; }
    static boolean draw(BlockState state, BlockGetter view, BlockPos pos, Direction direction) {
        return CACHE.shouldDrawSide(state, view, pos, direction);
    }
    static void fast(String[][] pairs) {
        SodiumClientMod.options().quality.leavesQuality = SodiumOptions.LeavesQuality.FAST;
        for (var pair : pairs) {
            var first = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(pair[0])).defaultBlockState();
            var second = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(pair[1])).defaultBlockState();
            ClientChecks.check(first.skipRendering(second, Direction.EAST), "Fast leaves culling remains intact");
        }
    }
}
