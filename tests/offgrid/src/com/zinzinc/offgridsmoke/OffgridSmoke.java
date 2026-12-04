// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.offgridsmoke;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;

@Mod("offgrid_smoke")
public final class OffgridSmoke {
    private static boolean started, checked;
    private static int frames;
    private static long checkedAt;
    public OffgridSmoke() {
        Thread watchdog = new Thread(() -> {
            try { Thread.sleep(180_000); } catch (InterruptedException ignored) { return; }
            System.err.println("OFFGRID FAIL: watchdog timeout"); finish(1);
        }, "offgrid-smoke-watchdog");
        watchdog.setDaemon(true); watchdog.start();
    }
    public static void frame() {
        try {
            if (ModLoader.hasErrors()) throw new AssertionError(ModLoader.getLoadingErrors());
            Minecraft mc = Minecraft.getInstance();
            if (mc.getOverlay() != null) return;
            if (!started && mc.screen instanceof TitleScreen) {
                started = true;
                if (System.getProperty("offgridSmoke.mode").equals("absent")) {
                    System.out.println("OFFGRID ABSENT PASS"); finish(0); return;
                }
                var settings = new LevelSettings("Offgrid checks", GameType.CREATIVE, false, Difficulty.NORMAL,
                        true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("test-" + System.nanoTime(), settings,
                        new WorldOptions(12345, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                                .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            }
            if (started && !checked && mc.level != null && mc.player != null && ++frames > 60) {
                checked = true;
                OffgridChecks.run();
                checkedAt = System.nanoTime();
            }
            if (checked && System.nanoTime() - checkedAt > 2_000_000_000L) { OffgridChecks.afterRendering(); finish(0); }
        } catch (Throwable failure) { failure.printStackTrace(); finish(1); }
    }
    private static void finish(int code) {
        System.out.flush(); System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }
}
