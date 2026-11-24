// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.afksmoke;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;

/** Keeps optional-mod classes out of the absent-mode entrypoint's verification. */
@Mod("afk_smoke")
public final class AfkEntrypoint {
    private static int frames;

    public AfkEntrypoint() {
        if (!Boolean.getBoolean("afkSmoke.absent")) AfkSmoke.startWatchdog();
    }

    public static void frame() {
        if (!Boolean.getBoolean("afkSmoke.absent")) {
            AfkSmoke.frame();
            return;
        }
        var mc = Minecraft.getInstance();
        if (mc.getOverlay() != null || !(mc.screen instanceof TitleScreen) || ++frames < 5) return;
        try {
            if (ModLoader.hasErrors()) throw new AssertionError(ModLoader.getLoadingErrors());
            for (String type : new String[]{"com.replaymod.core.ReplayMod",
                    "com.ji.afkcinematic.variants.v1_21_1.afk.AFKDetector"}) {
                try { Class.forName(type); throw new AssertionError("Unexpected optional class: " + type); }
                catch (ClassNotFoundException expected) { }
            }
            if (Boolean.getBoolean("afkSmoke.visualsOnly")) {
                Class.forName("team.creative.enhancedvisuals.common.handler.ExplosionHandler");
                System.out.println("VISUALS ONLY PASS: EnhancedVisuals loads without Replay or AFK");
            }
            System.out.println("AFK ABSENT PASS: packaged patch reached title without AFK or Replay");
            finish(0);
        } catch (Throwable failure) {
            failure.printStackTrace(); finish(1);
        }
    }

    private static void finish(int code) {
        System.out.flush(); System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }
}
