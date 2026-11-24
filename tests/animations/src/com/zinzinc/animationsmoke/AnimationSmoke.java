// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.animationsmoke;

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

@Mod("animation_smoke")
public final class AnimationSmoke {
    private static boolean started;
    private static int frames;
    private static int worldFrames;
    private static boolean checked;

    public AnimationSmoke() {
        Thread watchdog = new Thread(() -> {
            try { Thread.sleep(180_000); } catch (InterruptedException ignored) { return; }
            System.err.println("ANIMATION FAIL: watchdog timeout");
            finish(1);
        }, "animation-smoke-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    public static void frame() {
        try {
            if (ModLoader.hasErrors()) throw new AssertionError("Loading errors: " + ModLoader.getLoadingErrors());
            Minecraft mc = Minecraft.getInstance();
            if (mc.getOverlay() != null) return;
            if (!started && mc.screen instanceof TitleScreen && ++frames >= 5) {
                started = true;
                if (Boolean.getBoolean("animationSmoke.absent")) {
                    System.out.println("ANIMATION ABSENT PASS: packaged patch reached the main menu");
                    finish(0);
                    return;
                }
                var settings = new LevelSettings("Animation checks", GameType.CREATIVE, false, Difficulty.NORMAL,
                        true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("test-" + System.nanoTime(), settings,
                        new WorldOptions(12345, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                                .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            }
            if (started && mc.level != null && mc.player != null && ++worldFrames >= 60) {
                if (!checked) {
                    checked = true;
                    if (Boolean.getBoolean("animationSmoke.noTnm")) NoTouchMotionChecks.run();
                    else ClientChecks.run();
                }
                if (Boolean.getBoolean("animationSmoke.visual") && !LeadVisualChecks.frame()) return;
                finish(0);
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            finish(1);
        }
    }

    private static void finish(int code) {
        System.out.flush();
        System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }
}
