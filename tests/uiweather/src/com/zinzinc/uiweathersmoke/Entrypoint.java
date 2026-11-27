// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.uiweathersmoke;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;

@Mod("uiweather_smoke")
public final class Entrypoint {
    private static int stage, frames, checks;
    private static boolean inFrame;
    public static final String MODE = System.getProperty("compatSmoke.mode");
    public static final boolean BASELINE = Boolean.getBoolean("compatSmoke.baseline");

    public Entrypoint() {
        var watchdog = new Thread(() -> {
            try { Thread.sleep(240_000); } catch (InterruptedException ignored) { return; }
            System.err.println("COMPAT FAIL: timeout at " + MODE + " stage " + stage); finish(1);
        }, "uiweather-smoke-watchdog");
        watchdog.setDaemon(true); watchdog.start();
    }

    public static void frame() {
        if (inFrame) return;
        inFrame = true;
        try {
            var mc = Minecraft.getInstance();
            if (ModLoader.hasErrors()) throw new AssertionError(ModLoader.getLoadingErrors());
            if (mc.getOverlay() != null) return;
            if (stage == 0 && mc.screen instanceof TitleScreen && ++frames >= 5) {
                if (MODE.equals("absent") || MODE.equals("visuals")) {
                    if (MODE.equals("visuals")) Class.forName("team.creative.enhancedvisuals.common.handler.RainHandler").getConstructor().newInstance();
                    for (String type : new String[]{"com.replaymod.core.ReplayMod", "dev.ryanhcode.sable.Sable", "com.minenash.seamless_loading_screen.OnLeaveHelper"}) {
                        try { Class.forName(type); throw new AssertionError("Unexpected " + type); }
                        catch (ClassNotFoundException expected) { checks++; }
                    }
                    pass(); return;
                }
                if (MODE.equals("ui")) UiChecks.configure();
                createWorld(mc); stage = 1; frames = 0;
            } else if (stage == 1 && mc.level != null && mc.player != null && ++frames >= 80) {
                mc.setScreen(null);
                stage = 2;
                if (!BASELINE) ChatChecks.run();
                if (MODE.equals("ui")) UiChecks.begin();
                else if (MODE.equals("exit")) ExitChecks.begin();
                else if (MODE.equals("rain")) RainChecks.run();
            } else if (stage == 2) {
                if (MODE.equals("ui")) UiChecks.frame();
                else if (MODE.equals("exit")) ExitChecks.frame();
            }
        } catch (Throwable failure) { failure.printStackTrace(); finish(1); }
        finally { inFrame = false; }
    }

    private static void createWorld(Minecraft mc) {
        var settings = new net.minecraft.world.level.LevelSettings("Compatibility checks", net.minecraft.world.level.GameType.CREATIVE,
                false, net.minecraft.world.Difficulty.NORMAL, true, new net.minecraft.world.level.GameRules(),
                net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("test-" + System.nanoTime(), settings,
                new net.minecraft.world.level.levelgen.WorldOptions(12345, false, false), access -> access.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
                        .getHolderOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
    }

    public static void check(boolean condition, String message) {
        checks++; if (!condition) throw new AssertionError(message);
        System.out.println("COMPAT CHECK: " + message);
    }
    public static void pass() {
        System.out.println("COMPAT " + MODE + " " + (BASELINE ? "BASELINE" : "PATCHED") + " PASS: " + checks + " checks"); finish(0);
    }
    public static void finish(int code) {
        System.out.flush(); System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }
}
