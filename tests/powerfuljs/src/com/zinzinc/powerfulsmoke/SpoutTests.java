// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.powerfulsmoke;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.fluids.crafting.DataComponentFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("powerful_smoke")
@PrefixGameTestTemplate(false)
public final class SpoutTests {
    static Field field(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name); field.setAccessible(true); return field;
    }

    static Block block(String name) throws Exception {
        Object entry = Class.forName("com.simibubi.create.AllBlocks").getField(name).get(null);
        return (Block) entry.getClass().getMethod("get").invoke(entry);
    }

    static RecipeHolder<?> recipe(String id, SizedFluidIngredient fluid) throws Exception {
        var paramsType = Class.forName("com.simibubi.create.content.processing.recipe.ProcessingRecipeParams");
        var ctor = paramsType.getDeclaredConstructor(); ctor.setAccessible(true);
        Object params = ctor.newInstance();
        field(paramsType, "ingredients").set(params, NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.IRON_INGOT)));
        field(paramsType, "fluidIngredients").set(params, NonNullList.of(fluid, fluid));
        var recipe = (Recipe<?>) Class.forName("com.simibubi.create.content.fluids.transfer.FillingRecipe")
                .getConstructor(paramsType).newInstance(params);
        return new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("powerful_smoke", id), recipe);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void spoutRecipeLookup(GameTestHelper helper) throws Exception {
        if (!System.getProperty("powerfulSmoke.mode").equals("both")) { helper.succeed(); return; }
        helper.setBlock(new BlockPos(1, 1, 1), block("DEPOT"));
        helper.setBlock(new BlockPos(1, 3, 1), block("SPOUT"));
        Object depot = helper.getBlockEntity(new BlockPos(1, 1, 1));
        Object spout = helper.getBlockEntity(new BlockPos(1, 3, 1));
        var type = spout.getClass();
        var lookup = type.getMethod("pjs$getRunningRecipe");
        var cache = field(type, "pjs$cache");
        var ticks = field(type, "processingTicks");
        Object tankBehaviour = field(type, "tank").get(spout);
        var tank = (FluidTank) tankBehaviour.getClass().getMethod("getPrimaryHandler").invoke(tankBehaviour);
        depot.getClass().getMethod("setHeldItem", ItemStack.class).invoke(depot, new ItemStack(Items.IRON_INGOT));
        var manager = helper.getLevel().getRecipeManager();
        var saved = new ArrayList<RecipeHolder<?>>(manager.getRecipes());
        int checks = 0;
        try {
            var exact = SizedFluidIngredient.of(Fluids.WATER, 250);
            var tag = SizedFluidIngredient.of(FluidTags.WATER, 250);
            var component = new SizedFluidIngredient(new DataComponentFluidIngredient(
                    HolderSet.direct(Fluids.WATER.builtInRegistryHolder()),
                    DataComponentPredicate.builder().expect(DataComponents.CUSTOM_NAME, Component.literal("named water")).build(), false), 250);
            for (var required : List.of(exact, tag, component)) {
                var holder = recipe("lookup", required);
                manager.replaceRecipes(List.of(holder));
                for (int amount : new int[]{1, 249, 250, 1000}) {
                    var water = new FluidStack(Fluids.WATER, amount);
                    if (required == component) water.set(DataComponents.CUSTOM_NAME, Component.literal("named water"));
                    tank.setFluid(water);
                    cache.set(spout, null);
                    ticks.setInt(spout, 10);
                    helper.assertTrue(Objects.equals(lookup.invoke(spout), holder.id()), "Correct fluid did not match at amount " + amount);
                    helper.assertTrue(Objects.equals(lookup.invoke(spout), holder.id()), "Cached lookup changed");
                    checks += 2;
                }
                for (FluidStack unmatched : List.of(new FluidStack(Fluids.LAVA, 250), FluidStack.EMPTY)) {
                    tank.setFluid(unmatched);
                    cache.set(spout, null);
                    helper.assertTrue(lookup.invoke(spout) == null, "Wrong/empty fluid matched");
                    checks++;
                }
                if (required == component) {
                    tank.setFluid(new FluidStack(Fluids.WATER, 250));
                    cache.set(spout, null);
                    helper.assertTrue(lookup.invoke(spout) == null, "Component predicate was ignored");
                    checks++;
                }
            }
            helper.assertTrue(!exact.test(new FluidStack(Fluids.WATER, 1)), "Quantity-sensitive control unexpectedly matched");
            checks++;
            var wrongFluid = recipe("wrong_fluid", SizedFluidIngredient.of(Fluids.LAVA, 250));
            var correctFluid = recipe("correct_fluid", exact);
            manager.replaceRecipes(List.of(wrongFluid, correctFluid));
            tank.setFluid(new FluidStack(Fluids.WATER, 1));
            cache.set(spout, null);
            helper.assertTrue(Objects.equals(lookup.invoke(spout), correctFluid.id()), "Lookup failed to skip wrong recipe");
            checks++;
            depot.getClass().getMethod("setHeldItem", ItemStack.class).invoke(depot, new ItemStack(Items.DIRT));
            cache.set(spout, null);
            helper.assertTrue(lookup.invoke(spout) == null, "Wrong item matched");
            ticks.setInt(spout, -1);
            helper.assertTrue(lookup.invoke(spout) == null, "Idle spout reported a recipe");
            helper.assertTrue((int) type.getMethod("pjs$getMaxProgress").invoke(spout) == 20, "Max progress changed");
            type.getMethod("pjs$setProgress", int.class).invoke(spout, 7);
            helper.assertTrue((int) type.getMethod("pjs$getProgress").invoke(spout) == 7, "Progress setter changed");
            helper.assertTrue((boolean) type.getMethod("pjs$running").invoke(spout), "Running state changed");
            checks += 5;
        } finally { manager.replaceRecipes(saved); }
        System.out.println("POWERFUL SPOUT PASS: " + checks + " checks on a real spout/depot, recipes, fluids, components and progress");
        helper.succeed();
    }
}
