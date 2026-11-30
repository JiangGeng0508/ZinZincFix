// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix;

import com.mojang.logging.LogUtils;
import com.zinzinc.chorefix.compat.DynamicWaterSources;
import com.zinzinc.chorefix.config.ActivePatches;
import com.zinzinc.chorefix.config.Patch;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.slf4j.Logger;

@Mod(ZinZincFix.MODID)
public final class ZinZincFix {
    public static final String MODID = "zinzincfix";
    public static final Logger LOGGER = LogUtils.getLogger();
    private static ModConfigSpec.IntValue cuttingBatchSize;

    public ZinZincFix(ModContainer container, IEventBus bus) {
        DynamicWaterSources.register(bus);
        var builder = new ModConfigSpec.Builder();
        for (Patch patch : Patch.values()) {
            builder.comment(patch.comment).translation("zinzincfix.configuration." + patch.path)
                    .gameRestart().define(patch.path, true);
        }
        cuttingBatchSize = builder.comment("Hands-On Delight: maximum ingredients processed per completed cutting-board sequence.")
                .translation("zinzincfix.configuration.gameplay.handsOnCuttingBatchSize")
                .gameRestart().defineInRange("gameplay.handsOnCuttingBatchSize", 1, 1, 16);
        container.registerConfig(ModConfig.Type.STARTUP, builder.build(), Patch.FILE);
        if (ActivePatches.enabled(Patch.TREE_LEAF_GROUPS) && ModList.get().isLoaded("treephysics")
                && ModList.get().isLoaded("creategarnished")) bus.addListener(ZinZincFix::addLeafGroups);
    }

    public static int cuttingBatchSize() {
        return cuttingBatchSize.get();
    }

    private static void addLeafGroups(AddPackFindersEvent event) {
        event.addPackFinders(ResourceLocation.fromNamespaceAndPath(MODID, "packs/leaf_groups"),
                PackType.SERVER_DATA, Component.translatable("zinzincfix.configuration.gameplay.treeLeafGroups"),
                PackSource.BUILT_IN, true, Pack.Position.TOP);
    }
}
