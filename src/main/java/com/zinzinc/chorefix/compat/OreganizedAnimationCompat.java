// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.compat;

import com.zinzinc.chorefix.config.ActivePatches;
import com.zinzinc.chorefix.config.Patch;
import com.zinzinc.chorefix.ZinZincFix;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Uses Oreganized's own synchronized push state, including for remote players. */
@EventBusSubscriber(modid = ZinZincFix.MODID, value = Dist.CLIENT)
public final class OreganizedAnimationCompat {
    private static Method pushing;
    private static Class<?> legacyHolder;
    private static Method legacyProgress;
    private static boolean initialized;
    private static boolean failed;

    private OreganizedAnimationCompat() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        if (ActivePatches.enabled(Patch.PUNCHY_PUSH)) event.enqueueWork(OreganizedAnimationCompat::registerPunchy);
    }

    public static void initialize() {
        if (initialized) return;
        initialized = true;
        try {
            pushing = Class.forName("galena.oreganized.plumbum.world.block.PushableBlockEntity")
                    .getMethod("isPushing", Entity.class);
        } catch (ClassNotFoundException absent) {
            try {
                legacyHolder = Class.forName("galena.oreganized.world.IDoorProgressHolder");
                legacyProgress = legacyHolder.getMethod("oreganised$getOpeningProgress");
            } catch (ClassNotFoundException alsoAbsent) {
                // Oreganized is optional.
            } catch (ReflectiveOperationException ex) {
                reportFailure(ex);
            }
        } catch (ReflectiveOperationException ex) {
            reportFailure(ex);
        }
    }

    public static boolean isPushing(Entity entity) {
        if (!(entity instanceof Player)) return false;
        initialize();
        if (failed) return false;
        try {
            if (pushing != null) return (boolean) pushing.invoke(null, entity);
            return legacyHolder != null && legacyHolder.isInstance(entity)
                    && (int) legacyProgress.invoke(entity) > 0;
        } catch (ReflectiveOperationException ex) {
            reportFailure(ex);
            return false;
        }
    }

    public static boolean isPushing(UUID uuid) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null && isPushing(minecraft.level.getPlayerByUUID(uuid));
    }

    public static boolean isLocalPlayerPushing() {
        return isPushing(Minecraft.getInstance().player);
    }

    public static boolean isUnchangedPushableUpdate(BlockState oldState, BlockState newState) {
        if (oldState == null || oldState != newState) return false;
        String name = newState.getBlock().getClass().getName();
        return name.equals("galena.oreganized.plumbum.world.block.LeadDoorBlock")
                || name.equals("galena.oreganized.plumbum.world.block.LeadTrapdoorBlock")
                || name.equals("galena.oreganized.plumbum.world.block.SturdyLeverBlock")
                || name.equals("galena.oreganized.content.block.LeadDoorBlock")
                || name.equals("galena.oreganized.content.block.LeadTrapdoorBlock");
    }

    public static void registerPunchy() {
        initialize();
        if (pushing == null && legacyProgress == null) return;
        try {
            Class<?> api = Class.forName("punchy.api.PunchyApi");
            BooleanSupplier active = OreganizedAnimationCompat::isLocalPlayerPushing;
            // Oreganized renders the pushing hands through RenderHandEvent itself.
            // Hide Punchy's skin, sleeves, armour and held-item pass for that duration.
            api.getMethod("hideArms", String.class, BooleanSupplier.class)
                    .invoke(null, ZinZincFix.MODID, active);
            api.getMethod("hideArmorOnArms", String.class, BooleanSupplier.class)
                    .invoke(null, ZinZincFix.MODID, active);
            api.getMethod("hideHands", String.class, BooleanSupplier.class)
                    .invoke(null, ZinZincFix.MODID, active);
        } catch (ClassNotFoundException absent) {
            // Punchy is optional.
        } catch (ReflectiveOperationException ex) {
            ZinZincFix.LOGGER.warn("Could not register Oreganized pushing compatibility with Punchy", ex);
        }
    }

    public static boolean shouldUsePushingPose(Entity entity) {
        // Leave the animated body to TNM, including when no contact is in reach.
        return !Boolean.getBoolean("zinzincfix.mod.touch_n_motion") && isPushing(entity);
    }

    private static void reportFailure(Exception ex) {
        if (!failed) ZinZincFix.LOGGER.warn("Could not read Oreganized's pushing state", ex);
        failed = true;
    }
}
