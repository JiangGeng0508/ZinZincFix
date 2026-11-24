// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.startupsmoke;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.LoadingErrorScreen;
import net.neoforged.neoforge.registries.RegisterEvent;
import java.io.File;

@Mod("startup_smoke")
public final class StartupSmoke {
    public static int shaderFailures, errorFrames;
    private static int framesWithoutOverlay, titleFrames;
    private static boolean introSeen;

    public StartupSmoke(IEventBus bus) {
        if (!Boolean.getBoolean("startupSmoke.healthy")) bus.addListener((RegisterEvent event) -> {
            if (event.getRegistryKey().equals(Registries.ITEM))
                throw new IllegalStateException("STARTUP SMOKE: intentional registry failure");
        });
        Thread watchdog = new Thread(() -> {
            try { Thread.sleep(180_000); } catch (InterruptedException ignored) { return; }
            System.err.println("STARTUP FAIL: client did not reach an asserted outcome within 180 seconds");
            finish(1);
        }, "startup-smoke-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    public static void afterFrame() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getOverlay() != null || mc.screen == null) return;
        framesWithoutOverlay++;
        introSeen |= mc.screen.getClass().getName().endsWith("IntroScreen");
        try {
            if (Boolean.getBoolean("startupSmoke.healthy")) {
                if (!(mc.screen instanceof TitleScreen) || ++titleFrames < 4) return;
                check(mc.isGameLoadFinished() && !ModLoader.hasErrors(), "Healthy startup failed");
                if (Boolean.getBoolean("startupSmoke.intro")) {
                    check(introSeen, "Intro was never displayed");
                    var intro = Class.forName("noobtrieu.reimaginedintro.client.IntroManager");
                    check((boolean) intro.getMethod("isIntroComplete").invoke(null), "Intro did not finish");
                }
                System.out.println("STARTUP HEALTHY PASS: title rendered after normal startup; introSeen=" + introSeen);
            } else {
                boolean recovered = Boolean.getBoolean("startupSmoke.reloadFailure");
                if (Boolean.getBoolean("startupSmoke.baseline") && recovered) {
                    if (framesWithoutOverlay < 30) return;
                    check(shaderFailures == 2, "Did not exercise resource recovery");
                    check(!mc.isGameLoadFinished() && errorFrames == 0, "Baseline did not reproduce black screen gate");
                    check(!(mc.screen instanceof LoadingErrorScreen), "Baseline showed errors");
                    System.out.println("STARTUP BASELINE PASS: 30 frames with no overlay, unfinished render gate, hidden errors; screen=" + mc.screen.getClass().getName());
                } else {
                    if (errorFrames < 3) return;
                    check(mc.screen instanceof LoadingErrorScreen && mc.isGameLoadFinished(), "Error screen cannot render");
                    check(ModLoader.hasErrors(), "Failure was swallowed");
                    check(shaderFailures == (recovered ? 2 : 0), "Unexpected shader retry count");
                    check(!introSeen, "Intro stole error screen");
                    check(ModLoader.getLoadingErrors().stream().anyMatch(issue -> {
                        for (Throwable t = issue.cause(); t != null; t = t.getCause())
                            if (String.valueOf(t.getMessage()).contains("STARTUP SMOKE: intentional registry failure")) return true;
                        return false;
                    }), "Original registration failure missing");
                    System.out.println("STARTUP ERROR PASS: actual error screen rendered " + errorFrames + " frames; shaderFailures=" + shaderFailures);
                }
            }
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                image.writeToFile(new File(mc.gameDirectory, "outcome.png"));
            }
            finish(0);
        } catch (Throwable failure) { failure.printStackTrace(); finish(1); }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    static void finish(int code) {
        System.out.flush(); System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }
}
