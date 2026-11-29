// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import com.zinzinc.chorefix.ZinZincFix;
import com.zinzinc.chorefix.config.ActivePatches;
import com.zinzinc.chorefix.config.Patch;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.FishingRodItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Keeps Punchy's fishing rod and both hands on the same vanilla transform as the line. */
@EventBusSubscriber(modid = ZinZincFix.MODID, value = Dist.CLIENT)
public final class PunchyFishingCompat {
    private PunchyFishingCompat() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        if (ActivePatches.enabled(Patch.PUNCHY_FISHING_LINE)) {
            event.enqueueWork(PunchyFishingCompat::registerPunchy);
        }
    }

    private static void registerPunchy() {
        try {
            Class<?> api = Class.forName("punchy.api.PunchyApi");
            Predicate<Object> fishingRod = stack -> stack instanceof ItemStack item
                    && !item.isEmpty() && item.getItem() instanceof FishingRodItem;
            api.getMethod("leaveBothHandsToMinecraft", String.class, Predicate.class)
                    .invoke(null, ZinZincFix.MODID, fishingRod);
        } catch (ClassNotFoundException absent) {
            // Punchy is optional.
        } catch (ReflectiveOperationException ex) {
            ZinZincFix.LOGGER.warn("Could not register fishing compatibility with Punchy", ex);
        }
    }
}
