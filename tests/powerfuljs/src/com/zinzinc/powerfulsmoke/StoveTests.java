// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.powerfulsmoke;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

@GameTestHolder("powerful_smoke")
@PrefixGameTestTemplate(false)
public final class StoveTests {
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void stoveStateAndRecipes(GameTestHelper helper) throws Exception {
        if (!Boolean.getBoolean("powerfulSmoke.stove")) { helper.succeed(); return; }
        var pos = new BlockPos(2, 1, 2);
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("farmersdelight:stove"));
        helper.setBlock(pos, block.defaultBlockState().setValue(BlockStateProperties.LIT, true));
        var stove = helper.getBlockEntity(pos);
        var type = stove.getClass();
        boolean inherited = type.getSuperclass().getSimpleName().equals("AbstractStoveBlockEntity");
        var stateType = inherited ? type.getSuperclass() : type;
        var items = (ItemStackHandler) SpoutTests.field(stateType, inherited ? "items" : "inventory").get(stove);
        var actualProgress = (int[]) SpoutTests.field(stateType, inherited ? "cookingProgress" : "cookingTimes").get(stove);
        var actualTime = (int[]) SpoutTests.field(stateType, inherited ? "cookingTime" : "cookingTimesTotal").get(stove);
        var slots = type.getMethod("pjs$getSlots");
        var progress = type.getMethod("pjs$getProgress");
        var maximum = type.getMethod("pjs$getMaxProgress");
        var setProgress = type.getMethod("pjs$setProgress", int[].class);
        var running = type.getMethod("pjs$running");
        var lookup = type.getMethod("pjs$getRunningRecipe");
        helper.assertTrue((int) slots.invoke(stove) == items.getSlots(), "Slot count does not match real inventory");
        helper.assertTrue(progress.invoke(stove) == actualProgress, "Progress is detached from cooking state");
        helper.assertTrue(maximum.invoke(stove) == actualTime, "Max progress is detached from cooking state");
        helper.assertTrue(!(boolean) running.invoke(stove), "Empty stove reports running");
        var manager = helper.getLevel().getRecipeManager();
        var saved = new ArrayList<RecipeHolder<?>>(manager.getRecipes());
        int checks = 4;
        try {
            var recipe = new RecipeHolder<>(ResourceLocation.parse("powerful_smoke:stove"),
                    new CampfireCookingRecipe("", CookingBookCategory.FOOD, Ingredient.of(Items.BEEF), new ItemStack(Items.COOKED_BEEF), 0, 20));
            manager.replaceRecipes(List.of(recipe));
            for (int slot = 0; slot < items.getSlots(); slot++) {
                items.setStackInSlot(slot, new ItemStack(Items.BEEF));
                actualTime[slot] = 20;
            }
            helper.assertTrue((boolean) running.invoke(stove), "Occupied stove reports idle");
            var recipes = (List<?>) lookup.invoke(stove);
            helper.assertTrue(recipes.size() == items.getSlots(), "Wrong number of recipes");
            for (var result : recipes) {
                helper.assertTrue(result.equals(Optional.of(recipe.id())), "Real cooking recipe not found");
                checks++;
            }
            helper.assertTrue(lookup.invoke(stove).equals(recipes), "Cached recipe lookup changed");
            items.setStackInSlot(0, new ItemStack(Items.DIRT));
            helper.assertTrue(((List<?>) lookup.invoke(stove)).getFirst().equals(Optional.empty()), "Stale recipe for changed item");
            items.setStackInSlot(0, ItemStack.EMPTY);
            helper.assertTrue(((List<?>) lookup.invoke(stove)).getFirst().equals(Optional.empty()), "Empty slot reports recipe");
            items.setStackInSlot(0, new ItemStack(Items.BEEF));
            int[] nearDone = new int[items.getSlots()];
            Arrays.fill(nearDone, 19);
            setProgress.invoke(stove, (Object) nearDone);
            helper.assertTrue(Arrays.equals(actualProgress, nearDone), "Script progress setter did not update real state");
            // Exercise the actual game tick: the script's progress must complete cooking.
            stateType.getMethod(inherited ? "serverTick" : "cookingTick", Level.class, BlockPos.class, BlockState.class, stateType)
                    .invoke(null, helper.getLevel(), stove.getBlockPos(), stove.getBlockState(), stove);
            for (int slot = 0; slot < items.getSlots(); slot++) {
                helper.assertTrue(items.getStackInSlot(slot).isEmpty(), "Script progress did not finish cooking at slot " + slot);
                checks++;
            }
            helper.assertTrue(!(boolean) running.invoke(stove), "Completed stove still reports running");
            for (var result : (List<?>) lookup.invoke(stove)) {
                helper.assertTrue(result.equals(Optional.empty()), "Completed recipe remained cached");
                checks++;
            }
            checks += 7;
        } finally { manager.replaceRecipes(saved); }
        System.out.println("POWERFUL STOVE PASS: " + checks + " checks on real slots, cached recipes, inherited state and cooking ticks");
        helper.succeed();
    }
}
