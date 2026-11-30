// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.animationsmoke;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import java.nio.ByteBuffer;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.player.Player;

final class ParCoolFastRunChecks {
    private ParCoolFastRunChecks() {}

    static void run(Minecraft mc, boolean patched) throws ReflectiveOperationException {
        checkPlayer(mc.player, patched);
        checkPlayer(new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "FastRunProbe")), patched);
        System.out.println("PARCOOL FAST RUN PASS: local and remote takeoff, airborne ticks, landing and stop");
    }

    private static void checkPlayer(AbstractClientPlayer player, boolean patched) throws ReflectiveOperationException {
        Class<?> animationClass = Class.forName("com.alrex.parcool.common.attachment.client.Animation");
        Object animation = animationClass.getMethod("get", Player.class).invoke(null, player);
        var hasAnimator = animationClass.getMethod("hasAnimator");
        var removeAnimator = animationClass.getMethod("removeAnimator");
        Class<?> parkourClass = Class.forName("com.alrex.parcool.common.attachment.common.Parkourability");
        Object parkour = parkourClass.getMethod("get", Player.class).invoke(null, player);
        Class<?> fastRunClass = Class.forName("com.alrex.parcool.common.action.impl.FastRun");
        Object fastRun = parkourClass.getMethod("get", Class.class).invoke(parkour, fastRunClass);
        var start = fastRunClass.getMethod("start", Player.class, parkourClass, ByteBuffer.class);
        var work = fastRunClass.getMethod("onWorkingTickInClient", Player.class, parkourClass);
        var finish = fastRunClass.getMethod("finish", Player.class);
        var active = fastRunClass.getMethod("isDoing");
        Class<?> rotatorClass = Class.forName("com.alrex.parcool.client.animation.PlayerModelRotator");
        var rotatePre = animationClass.getMethod("rotatePre", AbstractClientPlayer.class, rotatorClass);
        var rotator = rotatorClass.getConstructor(PoseStack.class, Player.class, float.class, float.class)
                .newInstance(new PoseStack(), player, 0.5F, 0.0F);
        boolean wasGrounded = player.onGround();
        try {
            removeAnimator.invoke(animation);
            player.setOnGround(true);
            start.invoke(fastRun, player, parkour, ByteBuffer.allocate(0));
            work.invoke(fastRun, player, parkour);
            require((boolean) hasAnimator.invoke(animation), "fast run starts animating on the ground");

            player.setOnGround(false);
            rotatePre.invoke(animation, player, rotator);
            require((boolean) hasAnimator.invoke(animation) != patched, "takeoff removes an active fast-run animation");
            removeAnimator.invoke(animation);
            work.invoke(fastRun, player, parkour);
            require((boolean) hasAnimator.invoke(animation) != patched, "airborne ticks do not start fast-run animation");
            require((boolean) active.invoke(fastRun), "the fast-run action is still active");

            player.setOnGround(true);
            work.invoke(fastRun, player, parkour);
            require((boolean) hasAnimator.invoke(animation), "fast run resumes animating on landing");
            finish.invoke(fastRun, player);
            rotatePre.invoke(animation, player, rotator);
            require(!(boolean) hasAnimator.invoke(animation), "finishing the action still stops the animation");
        } finally {
            if ((boolean) active.invoke(fastRun)) finish.invoke(fastRun, player);
            removeAnimator.invoke(animation);
            player.setOnGround(wasGrounded);
        }
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
