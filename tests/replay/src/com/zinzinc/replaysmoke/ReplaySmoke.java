// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.replaysmoke;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.fml.common.Mod;

@Mod("replay_smoke")
public final class ReplaySmoke {
    private static int frames;

    public ReplaySmoke() {
        Thread watchdog = new Thread(() -> {
            try { Thread.sleep(180_000); } catch (InterruptedException e) { return; }
            System.err.println("REPLAY FAIL: watchdog timeout");
            finish(1);
        }, "replay-smoke-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    public static void afterFrame() {
        var mc = Minecraft.getInstance();
        if (mc.getOverlay() != null || ++frames < 5) return;
        if (System.getProperty("replaySmoke.layers") == null && !(mc.screen instanceof TitleScreen)) return;
        try {
            if (Boolean.getBoolean("replaySmoke.absent")) {
                try {
                    Class.forName("com.replaymod.core.ReplayMod");
                    throw new AssertionError("Unexpected Replay class");
                } catch (ClassNotFoundException expected) { }
                System.out.println("REPLAY ABSENT PASS: packaged patch loads without Replay");
                finish(0);
            } else if (System.getProperty("replaySmoke.layers") != null) {
                LayerChecks.afterFrame();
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
