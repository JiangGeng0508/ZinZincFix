// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.ragdollsmoke;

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

@Mod("ragdoll_smoke")
public final class RagdollSmoke {
    private static boolean started;
    private static int frames;

    public RagdollSmoke() {
        if (!Boolean.getBoolean("ragdollSmoke.absent")) ClientChecks.installCorpseLifetimeGuard();
        Thread watchdog = new Thread(() -> {
            try { Thread.sleep(300_000); } catch (InterruptedException ignored) { return; }
            System.err.println("RAGDOLL FAIL: watchdog timeout"); finish(1);
        }, "ragdoll-smoke-watchdog");
        watchdog.setDaemon(true); watchdog.start();
    }

    public static void afterFrame() {
        try {
            if (ModLoader.hasErrors()) throw new AssertionError("Loading errors: " + ModLoader.getLoadingErrors());
            Minecraft mc = Minecraft.getInstance();
            if (mc.getOverlay() != null) return;
            if (!started && mc.screen instanceof TitleScreen && ++frames >= 5) {
                started = true;
                if (Boolean.getBoolean("ragdollSmoke.absent")) {
                    if (Boolean.getBoolean("zinzincfix.compat.modernEmfRagdoll")) throw new AssertionError("Optional scope active without mods");
                    System.out.println("RAGDOLL ABSENT PASS: packaged patch loads without optional mods"); finish(0); return;
                }
                var settings = new LevelSettings("Ragdoll checks", GameType.CREATIVE, false, Difficulty.NORMAL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("test-" + System.nanoTime(), settings,
                        new WorldOptions(12345, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                                .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            }
            if (started && mc.level != null && mc.player != null) ClientChecks.frame();
        } catch (Throwable failure) { failure.printStackTrace(); finish(1); }
    }

    public static void finish(int code) {
        System.out.flush(); System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }
}
