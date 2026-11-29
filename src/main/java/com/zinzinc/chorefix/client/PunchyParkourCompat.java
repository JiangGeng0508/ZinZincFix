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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Leaves the local player's fast-running arms to Punchy, in either camera view. */
@EventBusSubscriber(modid = ZinZincFix.MODID, value = Dist.CLIENT)
public final class PunchyParkourCompat {
    private static final String ANIMATION_API = "com.alrex.parcool.api.unstable.animation.";
    private static final String FAST_RUNNING = "com.alrex.parcool.client.animation.impl.FastRunningAnimator";

    private PunchyParkourCompat() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        if (!ActivePatches.enabled(Patch.PUNCHY_FAST_RUN_HANDS)
                || !ModList.get().isLoaded("punchy") || !ModList.get().isLoaded("parcool")) return;
        try {
            var animationEvent = Class.forName(ANIMATION_API + "ParCoolAnimationInfoEvent").asSubclass(Event.class);
            Method getPlayer = animationEvent.getMethod("getPlayer");
            Method getAnimator = animationEvent.getMethod("getAnimator");
            Method getOption = animationEvent.getMethod("getOption");
            Class<?> part = Class.forName(ANIMATION_API + "AnimationPart");
            Method cancel = getOption.getReturnType().getMethod("cancel", part);
            Object leftArm = part.getField("LEFT_ARM").get(null);
            Object rightArm = part.getField("RIGHT_ARM").get(null);
            Method punchyActive = Class.forName("punchy.api.PunchyApi").getMethod("isActive");
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, animationEvent, e -> {
                Player player = (Player) invoke(getPlayer, e);
                if (!player.isLocalPlayer()) return;
                Object animator = invoke(getAnimator, e);
                if (animator == null || !FAST_RUNNING.equals(animator.getClass().getName())
                        || !Boolean.TRUE.equals(invoke(punchyActive, null))) return;
                Object option = invoke(getOption, e);
                // Use ParCool's per-part veto: keep its animator, body, legs and camera.
                invoke(cancel, option, leftArm);
                invoke(cancel, option, rightArm);
            });
        } catch (ReflectiveOperationException | LinkageError failure) {
            ZinZincFix.LOGGER.warn("Could not register Punchy / ParCool fast-running arm compatibility", failure);
        }
    }

    private static Object invoke(Method method, Object receiver, Object... args) {
        try {
            return method.invoke(receiver, args);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not apply Punchy / ParCool fast-running arm compatibility", failure);
        }
    }
}
