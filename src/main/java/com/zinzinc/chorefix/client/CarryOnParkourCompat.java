// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import com.zinzinc.chorefix.ZinZincFix;
import com.zinzinc.chorefix.config.ActivePatches;
import com.zinzinc.chorefix.config.Patch;
import java.lang.reflect.Method;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Gives the Carry On pose priority through ParCool's normal action lifecycle. */
@EventBusSubscriber(modid = ZinZincFix.MODID, value = Dist.CLIENT)
public final class CarryOnParkourCompat {
    private static final String ACTION_EVENT = "com.alrex.parcool.api.unstable.action.ParCoolActionEvent";
    private static final String CARRY_COMPAT = "strm.emfcompat.carryon.compat.CarryOnCompat";

    private CarryOnParkourCompat() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        if (!ActivePatches.enabled(Patch.CARRY_ON_PARKOUR)
                || !ModList.get().isLoaded("emf_compat_carry_on") || !ModList.get().isLoaded("parcool")) return;
        try {
            var start = Class.forName(ACTION_EVENT + "$TryToStart").asSubclass(Event.class);
            var continuation = Class.forName(ACTION_EVENT + "$TryToContinue").asSubclass(Event.class);
            Method getPlayer = Class.forName(ACTION_EVENT).getMethod("getPlayer");
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, start, e -> veto(e, getPlayer));
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, continuation, e -> veto(e, getPlayer));
        } catch (ReflectiveOperationException | LinkageError failure) {
            ZinZincFix.LOGGER.warn("Could not register Carry On / ParCool action compatibility", failure);
        }
    }

    private static void veto(Event event, Method getPlayer) {
        if (isCarrying((Player) invoke(getPlayer, event))) ((ICancellableEvent) event).setCanceled(true);
    }

    public static boolean isCarrying(Player player) {
        return CarryState.IS_CARRYING != null && Boolean.TRUE.equals(invoke(CarryState.IS_CARRYING, null, player));
    }

    private static Object invoke(Method method, Object receiver, Object... args) {
        try {
            return method.invoke(receiver, args);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not query Carry On / ParCool state", failure);
        }
    }

    private static final class CarryState {
        private static final Method IS_CARRYING = resolve();

        private static Method resolve() {
            try {
                return Class.forName(CARRY_COMPAT).getMethod("isCarrying", Player.class);
            } catch (ReflectiveOperationException | LinkageError failure) {
                ZinZincFix.LOGGER.warn("Could not find EMF Compat's Carry On state", failure);
                return null;
            }
        }
    }
}
