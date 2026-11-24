// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.treesmoke;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.fml.ModLoader;

public final class ClientEntrypoint {
    private static int frames;

    public static void frame() {
        var mc = Minecraft.getInstance();
        if (mc.getOverlay() != null || !(mc.screen instanceof TitleScreen) || ++frames < 5) return;
        try {
            if (ModLoader.hasErrors()) throw new AssertionError(ModLoader.getLoadingErrors());
            ClientChecks.run();
            TreeSmoke.finish(0);
        } catch (Throwable failure) { failure.printStackTrace(); TreeSmoke.finish(1); }
    }
}
