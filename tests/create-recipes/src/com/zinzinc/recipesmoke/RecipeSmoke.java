// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.recipesmoke;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

@Mod("recipe_smoke")
public final class RecipeSmoke {
    private static int checks;

    public RecipeSmoke() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
            var server = event.getServer();
            try {
                if (Boolean.getBoolean("recipeSmoke.baseline")) {
                    var codec = componentCodec("CreateRecipeComponents", "SIZED_FLUID_INGREDIENT");
                    var error = codec.parse(RegistryOps.create(JsonOps.INSTANCE, server.registryAccess()),
                            json("{\"type\":\"fluid_tag\",\"amount\":500,\"fluid_tag\":\"c:lava\"}")).error();
                    require(error.isPresent() && error.get().message().contains("minecraft:fluid_tag"), "exact baseline error");
                    System.out.println("CREATE RECIPE BASELINE PASS: original component rejects minecraft:fluid_tag");
                    server.halt(false);
                    return;
                }
                verify(server);
                // Exercise the actual KubeJS recipe reload a second time.
                server.reloadResources(server.getPackRepository().getSelectedIds()).whenComplete((ignored, error) -> server.execute(() -> {
                    try {
                        if (error != null) throw new AssertionError("Reload failed", error);
                        verify(server);
                        System.out.println("CREATE RECIPE PASS: " + checks + " checks; initial load and resource reload");
                        server.halt(false);
                    } catch (Throwable failure) { fail(failure); }
                }));
            } catch (Throwable failure) { fail(failure); }
        });
    }

    private static Codec<Object> componentCodec(String name, String field) throws Exception {
        var type = Class.forName("dev.latvian.mods.kubejs.create.recipe." + name).getField(field).get(null);
        var instance = type.getClass().getMethod("instance").invoke(type);
        @SuppressWarnings("unchecked") var codec = (Codec<Object>) instance.getClass().getMethod("codec").invoke(instance);
        return codec;
    }

    private static void verify(MinecraftServer server) throws Exception {
        var ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess());
        var fluidCodec = componentCodec("CreateRecipeComponents", "SIZED_FLUID_INGREDIENT");
        require(fluidCodec == Class.forName("com.simibubi.create.foundation.codec.CreateCodecs").getField("SIZED_FLUID_INGREDIENT").get(null), "Create fluid codec");
        var outputCodec = componentCodec("ProcessingOutputRecipeComponent", "TYPE");
        require(outputCodec == Class.forName("com.simibubi.create.content.processing.recipe.ProcessingOutput").getField("CODEC").get(null), "Create output codec");

        String[] fluids = {
                "{\"type\":\"fluid_tag\",\"amount\":500,\"fluid_tag\":\"c:lava\"}",
                "{\"type\":\"fluid_stack\",\"amount\":100,\"fluid\":\"minecraft:water\"}",
                "{\"type\":\"neoforge:single\",\"amount\":125,\"fluid\":\"minecraft:water\"}",
                "{\"type\":\"neoforge:components\",\"amount\":250,\"fluids\":\"minecraft:water\",\"components\":{\"minecraft:custom_name\":\"\\\"named\\\"\"}}"
        };
        for (String input : fluids) {
            var value = (SizedFluidIngredient) fluidCodec.parse(ops, json(input)).getOrThrow();
            var encoded = fluidCodec.encodeStart(ops, value).getOrThrow();
            require(encoded.getAsJsonObject().get("type").getAsString().startsWith("neoforge:"), "modern fluid serialization");
            var roundTrip = (SizedFluidIngredient) fluidCodec.parse(ops, encoded).getOrThrow();
            require(roundTrip.amount() == value.amount(), "fluid amount round trip");
            for (var candidate : new FluidStack[] {new FluidStack(Fluids.WATER, 1000), new FluidStack(Fluids.LAVA, 1000)}) {
                require(roundTrip.test(candidate) == value.test(candidate), "fluid match round trip");
            }
            if (input.contains("components")) {
                var named = new FluidStack(Fluids.WATER, 1000);
                named.set(DataComponents.CUSTOM_NAME, Component.literal("named"));
                require(value.test(named) && roundTrip.test(named), "components retained");
                require(!roundTrip.test(new FluidStack(Fluids.WATER, 1000)), "components still required");
            }
        }
        require(fluidCodec.parse(ops, json("{\"type\":\"invalid:type\",\"amount\":100,\"fluid\":\"minecraft:lava\"}")).error().isPresent(), "invalid ingredient still rejected");

        for (String input : new String[] {
                "{\"item\":{\"id\":\"minecraft:clay_ball\"},\"count\":3,\"chance\":0.5}",
                "{\"id\":\"minecraft:clay_ball\",\"count\":3,\"chance\":0.5}"
        }) {
            var output = outputCodec.parse(ops, json(input)).getOrThrow();
            var encoded = outputCodec.encodeStart(ops, output).getOrThrow();
            require(encoded.getAsJsonObject().has("id"), "modern output serialization");
            var roundTrip = outputCodec.parse(ops, encoded).getOrThrow();
            var stack = (ItemStack) roundTrip.getClass().getMethod("getStack").invoke(roundTrip);
            require(stack.is(Items.CLAY_BALL) && stack.getCount() == 3, "output item and count retained");
            require((float) roundTrip.getClass().getMethod("getChance").invoke(roundTrip) == 0.5F, "chance retained");
        }
        filling(server, "recipe_smoke:legacy_tag", 500, Fluids.LAVA);
        filling(server, "recipe_smoke:legacy_stack_output", 100, Fluids.WATER);
        filling(server, "recipe_smoke:script_fluid", 250, Fluids.LAVA);
        filling(server, "recipe_smoke:modern", 125, Fluids.WATER);
        var assembly = recipe(server, "create:sequenced_assembly/sturdy_sheet");
        var input = (net.minecraft.world.item.crafting.Ingredient) assembly.getClass().getMethod("getIngredient").invoke(assembly);
        require(input.test(new ItemStack(Items.OBSIDIAN)), "native sequence changed through KubeJS");
        var sequence = (java.util.List<?>) assembly.getClass().getMethod("getSequence").invoke(assembly);
        require(sequence.size() == 3, "native sequence steps retained");
        var nested = sequence.getFirst().getClass().getMethod("getRecipe").invoke(sequence.getFirst());
        var fluid = (SizedFluidIngredient) nested.getClass().getMethod("getRequiredFluid").invoke(nested);
        require(fluid.amount() == 500 && fluid.test(new FluidStack(Fluids.LAVA, 500)), "nested lava retained");
    }

    private static Recipe<?> recipe(MinecraftServer server, String id) {
        var value = server.getRecipeManager().byKey(ResourceLocation.parse(id));
        require(value.isPresent(), "recipe exists: " + id);
        return value.orElseThrow().value();
    }

    private static void filling(MinecraftServer server, String id, int amount, net.minecraft.world.level.material.Fluid expected) throws Exception {
        var recipe = recipe(server, id);
        var fluid = (SizedFluidIngredient) recipe.getClass().getMethod("getRequiredFluid").invoke(recipe);
        require(fluid.amount() == amount && fluid.test(new FluidStack(expected, amount)), "correct fluid: " + id);
        require(!fluid.test(new FluidStack(expected, amount - 1)), "quantity retained: " + id);
    }

    private static JsonElement json(String value) { return JsonParser.parseString(value); }
    private static void require(boolean value, String message) { checks++; if (!value) throw new AssertionError(message); }
    private static void fail(Throwable failure) {
        failure.printStackTrace();
        System.out.flush(); System.err.flush();
        Runtime.getRuntime().halt(1);
    }
}
