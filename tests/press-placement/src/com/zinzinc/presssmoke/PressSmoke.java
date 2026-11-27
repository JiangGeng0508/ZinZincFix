// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.presssmoke;

import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@JeiPlugin
public final class PressSmoke implements IModPlugin {
    private static IJeiRuntime runtime;
    public static Object lastDrawn;

    @Override public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("press_placement_smoke", "hydraulic");
    }
    @Override public void onRuntimeAvailable(IJeiRuntime value) { runtime = value; }

    @Mod("press_placement_smoke")
    public static final class Client {
        private boolean started, placementStarted;
        private volatile boolean placementPassed;
        private int ticks, nextPage;
        private List<Runnable> pages;
        private Runnable checkVisible;

        public Client() {
            if (Boolean.getBoolean("pressPlacementSmoke")) NeoForge.EVENT_BUS.addListener(this::tick);
        }

        private void tick(ClientTickEvent.Post ignored) {
            try {
                var mc = Minecraft.getInstance();
                if (mc.getOverlay() != null) return;
                if (!started && mc.screen instanceof TitleScreen) {
                    started = true;
                    var settings = new LevelSettings("Press placement", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                            true, new GameRules(), WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel("press-" + System.nanoTime(), settings,
                            new WorldOptions(12345, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                                    .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
                }
                if (mc.player == null || mc.getSingleplayerServer() == null) return;
                if (!placementStarted) {
                    placementStarted = true;
                    var server = mc.getSingleplayerServer();
                    var uuid = mc.player.getUUID();
                    server.execute(() -> {
                        try {
                            PlacementChecks.run(server.getPlayerList().getPlayer(uuid));
                            placementPassed = true;
                        } catch (Throwable failure) { fail(failure); }
                    });
                }
                if (++ticks > 1800) throw new AssertionError("Timed out waiting for JEI or placement checks");
                if (!placementPassed || runtime == null || ticks % 20 != 0) return;
                if (pages == null) {
                    var category = runtime.getRecipeManager().createRecipeCategoryLookup().get()
                            .filter(c -> c.getRecipeType().getUid().equals(ResourceLocation.parse("dndesires:hydraulic_compacting")))
                            .findFirst().orElseThrow();
                    pages = pages(category);
                    if (pages.size() != 11) throw new AssertionError("Expected 11 hydraulic recipes, got " + pages.size());
                }
                if (checkVisible != null) checkVisible.run();
                if (nextPage == pages.size()) {
                    System.out.println("PRESS PLACEMENT PASS: opened all " + pages.size() + " JEI pages");
                    mc.stop();
                    return;
                }
                pages.get(nextPage++).run();
            } catch (Throwable failure) { fail(failure); }
        }

        private <T> List<Runnable> pages(IRecipeCategory<T> category) {
            var gui = runtime.getGuiRuntime().getRecipesGui();
            return runtime.getRecipeManager().createRecipeLookup(category.getRecipeType()).get()
                    .<Runnable>map(recipe -> () -> {
                        lastDrawn = null;
                        gui.showRecipes(category, List.of(recipe), List.of());
                        checkVisible = () -> {
                            if (!gui.isOpen() || gui.getVisibleRecipeLayouts().stream().noneMatch(l -> l.getRecipe() == recipe)) {
                                throw new AssertionError("Missing hydraulic recipe layout: " + recipe);
                            }
                            if (!(recipe instanceof RecipeHolder<?> holder) || lastDrawn != holder.value()) {
                                throw new AssertionError("Hydraulic draw did not finish for " + recipe);
                            }
                        };
                    }).toList();
        }

        private static void fail(Throwable failure) {
            failure.printStackTrace();
            Runtime.getRuntime().halt(1);
        }
    }
}
