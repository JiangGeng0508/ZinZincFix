// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.presssmoke;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class PlacementChecks {
    static void run(ServerPlayer player) {
        var level = player.serverLevel();
        var base = player.blockPosition().above(4);
        level.setBlockAndUpdate(base.below(), Blocks.BEDROCK.defaultBlockState());
        player.setGameMode(GameType.SURVIVAL);
        for (var block : List.of(Blocks.STONE, Blocks.POLISHED_BLACKSTONE, Blocks.COBBLESTONE,
                Blocks.OAK_PLANKS, Blocks.BIRCH_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS,
                Blocks.CHERRY_PLANKS, Blocks.ACACIA_PLANKS, Blocks.JUNGLE_PLANKS, Blocks.MANGROVE_PLANKS,
                Blocks.BAMBOO_PLANKS, Blocks.WARPED_PLANKS, Blocks.CRIMSON_PLANKS)) {
            click(player, base, block, new ItemStack(block, 5), InteractionHand.MAIN_HAND, block, block, 4);
        }
        var creamCake = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("createfood:cream_cake"));
        require(creamCake != Blocks.AIR, "Create Food cream cake is required");
        click(player, base, creamCake, new ItemStack(Items.SWEET_BERRIES, 3), InteractionHand.MAIN_HAND,
                Blocks.CAKE, Blocks.AIR, 2);
        click(player, base, Blocks.WHITE_WOOL, new ItemStack(Items.BLUE_DYE, 3), InteractionHand.MAIN_HAND,
                Blocks.WHITE_WOOL, Blocks.AIR, 3);
        player.setGameMode(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(player, base, Blocks.STONE, new ItemStack(Blocks.STONE, 3), InteractionHand.OFF_HAND,
                Blocks.STONE, Blocks.STONE, 3);
        var grid = CraftingInput.of(2, 1, List.of(new ItemStack(Blocks.STONE), new ItemStack(Blocks.STONE)));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow();
        require(recipe.value().assemble(grid, level.registryAccess()).is(Items.STONE_PRESSURE_PLATE), "grid recipe");
    }

    private static void click(ServerPlayer player, BlockPos base, Block target, ItemStack stack, InteractionHand hand,
                              Block expectedBase, Block expectedAbove, int expectedCount) {
        var level = player.serverLevel();
        level.setBlockAndUpdate(base, target.defaultBlockState());
        level.setBlockAndUpdate(base.above(), Blocks.AIR.defaultBlockState());
        player.setItemInHand(hand, stack);
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(base.above()), Direction.UP, base, false);
        player.gameMode.useItemOn(player, level, stack, hand, hit);
        require(level.getBlockState(base).is(expectedBase) && level.getBlockState(base.above()).is(expectedAbove)
                && player.getItemInHand(hand).getCount() == expectedCount, target + " with " + stack.getItem());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
