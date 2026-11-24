// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.xaerosmoke;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;

@Mod("xaero_smoke")
public final class XaeroSmoke {
    private static int frames;

    public XaeroSmoke() {
        Thread watchdog = new Thread(() -> {
            try { Thread.sleep(180_000); } catch (InterruptedException e) { return; }
            System.err.println("XAERO FAIL: client timeout");
            finish(1);
        }, "xaero-smoke-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    public static void afterFrame() {
        var mc = Minecraft.getInstance();
        if (mc.getOverlay() != null || mc.screen == null) return;
        try {
            if (ModLoader.hasErrors()) throw new AssertionError("Mod loading failed");
            if (!(mc.screen instanceof TitleScreen) || ++frames < 5) return;
            String mode = System.getProperty("xaeroSmoke.mode");
            if (mode.equals("absent")) {
                try {
                    Class.forName("xaero.map.gui.GuiMap");
                    throw new AssertionError("Unexpected Xaero target");
                } catch (ClassNotFoundException expected) { }
                System.out.println("XAERO ABSENT PASS: packaged patch loads without Xaero");
            } else {
                ClientChecks.run(mode);
            }
            finish(0);
        } catch (Throwable e) {
            e.printStackTrace();
            finish(1);
        }
    }

    static void finish(int code) {
        System.out.flush(); System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }
}
