// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.treesmoke;

import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

public final class ClientChecks {
    private static int checks;
    private static final BlockPos ORIGIN = new BlockPos(0, 64, 0);

    public static void run() {
        boolean baseline = Boolean.getBoolean("treeSmoke.baseline");
        boolean sodium = Boolean.getBoolean("treeSmoke.sodium");
        Minecraft.getInstance().options.graphicsMode().set(GraphicsStatus.FANCY);
        ItemBlockRenderTypes.setFancy(true);
        if (sodium) SodiumChecks.fancy();
        String[][] pairs = {
                {"minecraft:oak_leaves", "creategarnished:chestnut_leaves"},
                {"minecraft:birch_leaves", "creategarnished:hazelnut_leaves"},
                {"minecraft:spruce_leaves", "creategarnished:pine_nut_leaves"},
                {"creategarnished:almond_leaves", "creategarnished:blossoming_almond_leaves"}};
        for (var pair : pairs) {
            var first = state(pair[0]); var second = state(pair[1]);
            check(ItemBlockRenderTypes.getChunkRenderType(second) == RenderType.cutoutMipped(), "Fancy texture layer: " + pair[1]);
            for (var direction : Direction.values()) {
                side(first, second, direction, baseline, sodium, "mixed canopy");
                side(second, first, direction, baseline, sodium, "reverse canopy");
                side(second, second, direction, baseline, sodium, "same fruit leaves");
                side(second, Blocks.AIR.defaultBlockState(), direction, true, sodium, "canopy exterior");
                side(second, Blocks.STONE.defaultBlockState(), direction, false, sodium, "opaque neighbor");
            }
        }
        side(state("creategarnished:almond_leaves"), Blocks.SPRUCE_LEAVES.defaultBlockState(), Direction.EAST, true, sodium, "different species");
        side(Blocks.OAK_LEAVES.defaultBlockState(), Blocks.OAK_LEAVES.defaultBlockState(), Direction.EAST, true, sodium, "native Fancy leaves unchanged");
        if (sodium) SodiumChecks.fast(pairs);
        System.out.println("TREE CLIENT " + (baseline ? "BASELINE" : "PATCHED") + " PASS: " + checks
                + " checks; Fancy texture layer, native side culling, exterior preservation; sodium=" + sodium);
    }

    private static void side(BlockState first, BlockState second, Direction direction, boolean expected,
            boolean sodium, String label) {
        var view = new PairView(first, second, direction);
        check(Block.shouldRenderFace(first, view, ORIGIN, direction, ORIGIN.relative(direction)) == expected, label);
        if (sodium) check(SodiumChecks.draw(first, view, ORIGIN, direction) == expected, "Sodium " + label);
    }

    private static BlockState state(String id) { return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState(); }
    static void check(boolean value, String message) { checks++; if (!value) throw new AssertionError(message); }

    private record PairView(BlockState first, BlockState second, Direction direction) implements BlockGetter {
        public BlockState getBlockState(BlockPos pos) { return pos.equals(ORIGIN) ? first : pos.equals(ORIGIN.relative(direction)) ? second : Blocks.AIR.defaultBlockState(); }
        public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        public int getHeight() { return 256; }
        public int getMinBuildHeight() { return 0; }
    }
}
