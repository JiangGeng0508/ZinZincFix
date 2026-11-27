// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.uiweathersmoke;

import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import static com.zinzinc.uiweathersmoke.Entrypoint.check;

public final class PanoramaFailures {
    public static boolean failNextRender;

    public static void run() throws Exception {
        var mc = Minecraft.getInstance();
        var target = mc.getMainRenderTarget();
        int width = mc.getWindow().getWidth(), height = mc.getWindow().getHeight();
        float pitch = mc.player.getXRot(), yaw = mc.player.getYRot();
        float previousPitch = mc.player.xRotO, previousYaw = mc.player.yRotO;
        int[] viewport = new int[4]; GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        failNextRender = true;
        try {
            Class.forName("me.slovuka.last_world_panorama.MainHandler").getMethod("capturePanorama", Minecraft.class).invoke(null, mc);
            check(!failNextRender, "capture reached the real renderer before injected failure");
            check(mc.getMainRenderTarget() == target, "render failure restores main target identity");
            check(mc.getWindow().getWidth() == width && mc.getWindow().getHeight() == height, "render failure restores window dimensions");
            check(mc.player.getXRot() == pitch && mc.player.getYRot() == yaw && mc.player.xRotO == previousPitch && mc.player.yRotO == previousYaw,
                    "render failure restores camera angles");
            int[] restored = new int[4]; GL11.glGetIntegerv(GL11.GL_VIEWPORT, restored);
            check(java.util.Arrays.equals(viewport, restored), "render failure restores viewport");
            check(GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING) == target.frameBufferId,
                    "render failure rebinds original framebuffer");
        } finally { failNextRender = false; }
    }
}
