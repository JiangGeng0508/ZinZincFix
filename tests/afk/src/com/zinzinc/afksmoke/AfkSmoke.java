// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.afksmoke;

import com.ji.afkcinematic.variants.v1_21_1.afk.AFKDetector;
import com.ji.afkcinematic.variants.v1_21_1.config.ConfigManager;
import com.ji.afkcinematic.variants.v1_21_1.session.CinematicSession;
import com.replaymod.core.ReplayMod;
import com.replaymod.recording.ReplayModRecording;
import com.replaymod.recording.Setting;
import com.replaymod.replay.ReplayModReplay;
import com.replaymod.replay.camera.CameraEntity;
import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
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
import org.lwjgl.glfw.GLFW;

/** Records an actual integrated world, opens it through Replay, then returns to gameplay. */
public final class AfkSmoke {
    private static int stage, frames, checks;
    private static boolean inFrame;
    private static boolean cameraInputCleared;
    private static boolean delayChecked;
    private static long tickStart;
    private static Path recording;

    public static void startWatchdog() {
        Thread watchdog = new Thread(() -> {
            try { Thread.sleep(240_000); } catch (InterruptedException ignored) { return; }
            System.err.println("AFK FAIL: watchdog timeout at stage " + stage);
            finish(1);
        }, "afk-smoke-watchdog");
        watchdog.setDaemon(true); watchdog.start();
    }

    public static void frame() {
        if (inFrame) return; // World transitions pump nested render frames.
        inFrame = true;
        try {
            if (ModLoader.hasErrors()) throw new AssertionError("Loading errors: " + ModLoader.getLoadingErrors());
            Minecraft mc = Minecraft.getInstance();
            if (mc.getOverlay() != null) return;
            if (stage == 0 && mc.screen instanceof TitleScreen && ++frames >= 5) {
                ReplayMod.instance.getSettingsRegistry().set(Setting.RECORD_SINGLEPLAYER, true);
                ReplayMod.instance.getSettingsRegistry().set(Setting.AUTO_START_RECORDING, true);
                ReplayMod.instance.getSettingsRegistry().set(Setting.AUTO_POST_PROCESS, false);
                ReplayMod.instance.getSettingsRegistry().set(Setting.RENAME_DIALOG, false);
                ConfigManager.getConfig().afkThresholdTicks = 9999;
                createWorld(mc); stage = 1; frames = 0;
            } else if (stage == 1 && mc.level != null && mc.player != null && ++frames >= 60) {
                mc.setScreen(null);
                GLFW.glfwFocusWindow(mc.getWindow().getWindow());
                check(!(mc.player instanceof CameraEntity) && mc.player.input != null, "normal player has gameplay input");
                check(AFKDetector.session().snapshot().state() == CinematicSession.State.IDLE_WAITING, "normal AFK context remains available");
                var recorder = ReplayModRecording.instance.getConnectionEventHandler().getPacketListener();
                check(recorder != null, "real world is recorded through native connection");
                var output = recorder.getClass().getDeclaredField("outputPath"); output.setAccessible(true);
                Path temporaryOutput = (Path) output.get(recorder);
                // GuiSavingReplay moves the finished file out of its staging
                // subfolder even when the default name is kept.
                recording = ReplayMod.instance.folders.getReplayFolder()
                        .resolve(temporaryOutput.getFileName()).toAbsolutePath().normalize();
                System.out.println("AFK RECORDING PATH: " + recording);
                tickStart = mc.player.tickCount;
                System.out.println("AFK GAMEPLAY INPUT CHECK: tick=" + tickStart + " focused=" + mc.isWindowActive() + " paused=" + mc.isPaused());
                mc.options.keyUp.setDown(true);
                stage = 2;
            } else if (stage == 2 && mc.player != null && mc.player.tickCount >= tickStart + 10) {
                check(mc.player.input.getMoveVector().lengthSquared() > 0, "native keyboard input still reaches gameplay");
                check(AFKDetector.session().snapshot().idleTicks() < 3, "movement still registers AFK activity");
                mc.options.keyUp.setDown(false);
                stage = 3;
                frames = 0;
                mc.level.disconnect(); // Match the normal "Save and Quit" path.
                mc.disconnect(new TitleScreen());
            } else if (stage == 3 && recording != null && Files.isRegularFile(recording)
                    && mc.level == null && mc.screen instanceof TitleScreen && ++frames >= 10) {
                // Replay opens the recording and builds its own CameraEntity and packet pipeline.
                System.out.println("AFK OPENING REAL REPLAY: " + recording);
                ReplayModReplay.instance.startReplay(recording.toFile());
                stage = 4; frames = 0;
            } else if (stage == 4 && mc.player instanceof CameraEntity camera && mc.level != null) {
                // The login packet path can assign KeyboardInput afterwards.
                // Recreate the reported inputless state on the real Replay camera;
                // subsequent normal client ticks exercise the original AFK listeners.
                if (!cameraInputCleared) {
                    camera.input = null;
                    cameraInputCleared = true;
                    System.out.println("AFK NULL INPUT STATE: real Replay CameraEntity");
                }
                if (++frames < 180) return;
                check(camera.input == null, "native Replay camera still has no vanilla input");
                check(AFKDetector.session().snapshot().state() == CinematicSession.State.NO_WORLD, "Replay does not count as AFK gameplay");
                var monitor = Class.forName("com.ji.afkcinematic.variants.v1_21_1.input.GameplayActivityMonitor");
                var previous = monitor.getDeclaredField("previousPlayer"); previous.setAccessible(true);
                check(previous.get(null) == null, "inputless activity tracker is reset");
                double x = camera.getX();
                camera.moveCamera(0.25, 0, 0);
                check(Math.abs(camera.getX() - x - 0.25) < 0.0001, "Replay camera movement is preserved");
                try (var screenshot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                    screenshot.writeToFile(mc.gameDirectory.toPath().resolve("replay-camera.png").toFile());
                }
                System.out.println("AFK REAL REPLAY PASS: native camera ticked for 180 frames with null input");
                ReplayModReplay.instance.getReplayHandler().endReplay();
                mc.setScreen(new TitleScreen());
                createWorld(mc); stage = 5; frames = 0;
            } else if (stage == 5 && mc.level != null && mc.player != null && !(mc.player instanceof CameraEntity) && ++frames >= 40) {
                check(mc.player.input != null, "returned player input is intact");
                check(AFKDetector.session().snapshot().state() == CinematicSession.State.IDLE_WAITING, "AFK gameplay context resumes");
                var field = Class.forName("com.ji.afkcinematic.variants.v1_21_1.input.GameplayActivityMonitor").getDeclaredField("previousPlayer");
                field.setAccessible(true);
                check(field.get(null) == mc.player, "tracker rebases on returning player");
                ConfigManager.getConfig().afkThresholdTicks = 40; // Only the isolated test uses a short delay.
                mc.setScreen(null);
                GLFW.glfwFocusWindow(mc.getWindow().getWindow());
                mc.options.keyUp.setDown(true);
                tickStart = mc.player.tickCount;
                stage = 6;
            } else if (stage == 6 && mc.player != null && mc.player.tickCount >= tickStart + 10) {
                check(mc.player.input.getMoveVector().lengthSquared() > 0, "returned gameplay input is processed");
                check(AFKDetector.session().snapshot().idleTicks() < 3, "returned movement resets idle timer");
                mc.options.keyUp.setDown(false);
                tickStart = mc.player.tickCount; frames = 0; stage = 7;
            } else if (stage == 7 && mc.player != null) {
                long idleTicks = mc.player.tickCount - tickStart;
                if (!delayChecked && idleTicks >= 20) {
                    check(!AFKDetector.session().active(), "AFK waits for its configured delay");
                    delayChecked = true;
                }
                if (AFKDetector.session().active()) {
                    check(idleTicks >= 35, "idle animation is not triggered immediately");
                    System.out.println("AFK IDLE TRIGGER PASS: waited " + idleTicks + " player ticks");
                    stage = 8; frames = 0;
                }
            } else if (stage == 8 && ++frames >= 20) {
                check(AFKDetector.session().active(), "native idle cinematic stays active");
                try (var screenshot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                    screenshot.writeToFile(mc.gameDirectory.toPath().resolve("afk-cinematic.png").toFile());
                }
                mc.options.keyUp.setDown(true);
                tickStart = mc.player.tickCount; stage = 9;
            } else if (stage == 9 && mc.player != null && mc.player.tickCount >= tickStart + 5) {
                check(!AFKDetector.session().active(), "movement exits the idle cinematic");
                mc.options.keyUp.setDown(false);
                System.out.println("AFK PATCHED PASS: " + checks + " checks; real Replay, input reset, return, delayed idle animation and movement exit");
                finish(0);
            }
        } catch (Throwable failure) {
            failure.printStackTrace(); finish(1);
        } finally {
            inFrame = false;
        }
    }

    private static void createWorld(Minecraft mc) {
        var settings = new LevelSettings("AFK Replay checks", GameType.CREATIVE, false, Difficulty.NORMAL,
                true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("test-" + System.nanoTime(), settings,
                new WorldOptions(12345, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
    }

    private static void check(boolean condition, String message) {
        checks++; if (!condition) throw new AssertionError(message);
    }

    private static void finish(int code) {
        System.out.flush(); System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }
}
