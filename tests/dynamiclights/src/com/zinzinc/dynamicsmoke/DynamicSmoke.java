// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.dynamicsmoke;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;

@Mod("dynamic_smoke")
public final class DynamicSmoke {
    public static volatile int initializations, lateRegistrations, wrongThreadRegistrations, listeners, applies;
    public static volatile boolean initOnMain, allAppliesOnMain = true, allListenerAddsOnMain = true;
    private static int frames;

    public DynamicSmoke() {
        Thread watchdog = new Thread(() -> {
            try { Thread.sleep(180_000); } catch (InterruptedException e) { return; }
            System.err.println("DYNAMIC FAIL: client timeout");
            finish(1);
        }, "dynamic-smoke-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    public static void afterFrame() {
        var mc = Minecraft.getInstance();
        if (mc.getOverlay() != null || mc.screen == null) return;
        try {
            if (ModLoader.hasErrors()) throw new AssertionError("Mod loading failed");
            if (!(mc.screen instanceof TitleScreen) || ++frames < 5) return;
            if (Boolean.getBoolean("dynamicSmoke.absent")) {
                try {
                    Class.forName("toni.sodiumdynamiclights.SodiumDynamicLights");
                    throw new AssertionError("Unexpected optional target");
                } catch (ClassNotFoundException expected) { }
                System.out.println("DYNAMIC ABSENT PASS: packaged patch loads without SodiumDynamicLights");
                finish(0);
            } else {
                ClientChecks.afterFrame();
            }
        } catch (Throwable e) {
            e.printStackTrace();
            finish(1);
        }
    }

    public static void finish(int code) {
        System.out.flush(); System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }
}
