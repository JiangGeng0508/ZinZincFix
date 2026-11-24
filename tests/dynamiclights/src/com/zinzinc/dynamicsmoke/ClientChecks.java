// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.dynamicsmoke;

import dev.lambdaurora.lambdynlights.api.DynamicLightHandlers;
import dev.lambdaurora.lambdynlights.api.item.ItemLightSources;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import toni.sodiumdynamiclights.SodiumDynamicLights;

import java.nio.file.Files;
import java.util.concurrent.CompletableFuture;

public final class ClientChecks {
    private static int stage;
    private static CompletableFuture<Void> reload;

    public static void afterFrame() throws Exception {
        var mc = Minecraft.getInstance();
        boolean baseline = Boolean.getBoolean("dynamicSmoke.baseline");
        if (stage == 0) {
            check(DynamicSmoke.initializations == 1 && SodiumDynamicLights.get() != null, "Initialization missing or duplicated");
            check(DynamicLightHandlers.getDynamicLightHandler(EntityType.BLAZE) != null, "Default entity light handlers missing");
            if (baseline) {
                check(DynamicSmoke.wrongThreadRegistrations == 1 && !DynamicSmoke.initOnMain, "Baseline did not register on worker thread");
                check(DynamicSmoke.applies == 0, "Baseline listener unexpectedly participated in first reload");
                check(ItemLightSources.getLuminance(new ItemStack(Items.DIAMOND), false) == 0, "Baseline did not miss first-load resource data");
                System.out.println("DYNAMIC BASELINE PASS: worker-thread registration and missed first-load dynamic light data reproduced");
                DynamicSmoke.finish(0);
            }
            check(DynamicSmoke.initOnMain && DynamicSmoke.wrongThreadRegistrations == 0, "Initialization still on wrong thread");
            check(DynamicSmoke.lateRegistrations == 0, "Late direct registration still used");
            check(DynamicSmoke.listeners == 1 && DynamicSmoke.allListenerAddsOnMain, "Listener registration incorrect");
            check(DynamicSmoke.applies == 1 && DynamicSmoke.allAppliesOnMain, "Listener missed first reload or applied on worker");
            check(ItemLightSources.getLuminance(new ItemStack(Items.DIAMOND), false) == 11, "Initial resource-pack luminance missing");
            check(ItemLightSources.getLuminance(new ItemStack(Items.DIAMOND), true) == 0, "Water-sensitive light behavior lost");
            Files.writeString(mc.gameDirectory.toPath().resolve("resourcepacks/dynamic-test/assets/dynamic_smoke/dynamiclights/item/diamond.json"),
                    "{\"item\":\"minecraft:diamond\",\"luminance\":4,\"water_sensitive\":true}");
            reload = mc.reloadResourcePacks();
            stage = 1;
        } else if (reload.isDone()) {
            reload.join();
            check(DynamicSmoke.initializations == 1 && DynamicSmoke.listeners == 1, "Reload duplicated initialization or registration");
            check(DynamicSmoke.applies == 2 && DynamicSmoke.allAppliesOnMain, "Subsequent reload failed");
            check(ItemLightSources.getLuminance(new ItemStack(Items.DIAMOND), false) == 4, "Changed luminance was not reloaded");
            check(DynamicLightHandlers.getDynamicLightHandler(EntityType.BLAZE) != null, "Default entity handlers lost after reload");
            System.out.println("DYNAMIC PATCHED PASS: main-thread registration before initial reload, resource-pack luminance 11 -> 4, water sensitivity and default handlers preserved; initialization/listener count=1");
            DynamicSmoke.finish(0);
        }
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
