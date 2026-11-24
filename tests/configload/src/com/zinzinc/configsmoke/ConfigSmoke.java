// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.configsmoke;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.core.registries.Registries;

@Mod("config_smoke")
public final class ConfigSmoke {
    public ConfigSmoke(IEventBus bus, ModContainer container) {
        if (Boolean.getBoolean("configSmoke.absent")) {
            try {
                boolean guarded = net.neoforged.neoforge.common.NeoForge.EVENT_BUS instanceof com.zinzinc.chorefix.client.LoadingGuardEventBus;
                if (guarded != net.neoforged.fml.loading.FMLEnvironment.dist.isClient())
                    throw new AssertionError("Game-bus guard must apply only on client, without optional mods");
                // The vanilla client hook used to be added unconditionally, even
                // when Moonlight was absent. Force transformation and inspect it.
                if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                    var screen = Class.forName("net.minecraft.client.gui.screens.inventory.CartographyTableScreen");
                    for (var method : screen.getDeclaredMethods()) {
                        if (method.getName().equals("containerTick"))
                            throw new AssertionError("Cartography hook applied without Moonlight");
                    }
                }
            } catch (Throwable failure) {
                failure.printStackTrace();
                TestExit.finish(1);
            }
            System.out.println("CONFIG ABSENT PASS: packaged patch loads without optional mods");
            TestExit.finish(0);
        }
        try {
            ClientChecks.early();
            container.registerConfig(ModConfig.Type.COMMON, ClientChecks.cardboardSpec(), "config-smoke-cardboard.toml");
            ClientChecks.register();
            if (!Boolean.getBoolean("configSmoke.failure")) {
                bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(ClientChecks::loadedPhase));
            }
            if (Boolean.getBoolean("configSmoke.complete")) {
                bus.addListener((FMLLoadCompleteEvent event) -> event.enqueueWork(() ->
                        ModLoader.addLoadingIssue(ModLoadingIssue.warning("CONFIG SMOKE: harmless warning"))));
            }
            if (Boolean.getBoolean("configSmoke.failure")) {
                bus.addListener((RegisterEvent event) -> {
                    if (event.getRegistryKey().equals(Registries.ITEM)) {
                        throw new IllegalStateException("CONFIG SMOKE: intentional registry failure");
                    }
                });
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            TestExit.finish(1);
        }
        if (Boolean.getBoolean("configSmoke.constructionFailure")) {
            throw new IllegalStateException("CONFIG SMOKE: intentional construction failure");
        }
    }
}
