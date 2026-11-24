// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.windsmoke;

import com.replaymod.core.ReplayMod;
import com.replaymod.recording.ReplayModRecording;
import com.replaymod.recording.Setting;
import com.replaymod.replay.ReplayModReplay;
import com.replaymod.replay.camera.CameraEntity;
import com.mojang.authlib.GameProfile;
import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.windcharge.WindCharge;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.Explosion;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import team.creative.enhancedvisuals.api.VisualCategory;
import team.creative.enhancedvisuals.client.VisualManager;
import team.creative.enhancedvisuals.client.sound.SoundMuteHandler;
import team.creative.enhancedvisuals.common.handler.VisualHandlers;

@Mod("wind_smoke")
public final class WindSmoke {
    private static int stage, frames, checks, gameplayExplosions, replayExplosions, playerId;
    private static boolean inFrame;
    private static Path recording;
    private static double originX, originY, originZ;
    private static Entity recordedOwner;

    public WindSmoke() {
        Thread watchdog = new Thread(() -> {
            try { Thread.sleep(240_000); } catch (InterruptedException ignored) { return; }
            System.err.println("WIND FAIL: watchdog at stage " + stage); finish(1);
        }, "wind-smoke-watchdog");
        watchdog.setDaemon(true); watchdog.start();
    }

    public static void explosion(Player player, Entity source, Class<?> sourceClass) {
        if (sourceClass == null || !WindCharge.class.isAssignableFrom(sourceClass)) return;
        Entity owner = source instanceof WindCharge wind ? wind.getOwner() : null;
        System.out.println("WIND SOURCE: stage=" + stage + " player=" + player.getClass().getSimpleName()
                + "/" + player.getId() + " source=" + source + " owner=" + owner
                + " same=" + (owner == player) + " recordedId=" + playerId);
        if (player instanceof CameraEntity) {
            replayExplosions++; recordedOwner = owner;
            try {
                var handler = ReplayModReplay.instance.getReplayHandler();
                var full = handler.getClass().getDeclaredField("fullReplaySender"); full.setAccessible(true);
                Object sender = full.get(handler);
                var actual = sender.getClass().getDeclaredField("actualID"); actual.setAccessible(true);
                System.out.println("WIND REPLAY IDENTITY: actualId=" + actual.getInt(sender)
                        + " currentCamera=" + (handler.getCameraEntity() == player)
                        + " liveOwner=" + (owner != null && player.level().getEntity(owner.getId()) == owner)
                        + " sameLevel=" + (owner != null && owner.level() == player.level())
                        + " loginOwner=" + (owner != null && owner.getUUID().equals(
                                ((CameraEntity) player).connection.getLocalGameProfile().getId())));
            } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
        }
        else gameplayExplosions++;
    }

    public static void frame() {
        if (inFrame) return;
        inFrame = true;
        try {
            if (ModLoader.hasErrors()) throw new AssertionError(ModLoader.getLoadingErrors());
            var mc = Minecraft.getInstance();
            if (mc.getOverlay() != null) return;
            if (stage == 0 && mc.screen instanceof TitleScreen && ++frames >= 5) {
                ReplayMod.instance.getSettingsRegistry().set(Setting.RECORD_SINGLEPLAYER, true);
                ReplayMod.instance.getSettingsRegistry().set(Setting.AUTO_START_RECORDING, true);
                ReplayMod.instance.getSettingsRegistry().set(Setting.AUTO_POST_PROCESS, false);
                ReplayMod.instance.getSettingsRegistry().set(Setting.RENAME_DIALOG, false);
                var settings = new LevelSettings("Wind Replay checks", GameType.CREATIVE, false, Difficulty.NORMAL,
                        true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("test", settings, new WorldOptions(12345, false, false),
                        access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                                .value().createWorldDimensions(), mc.screen);
                stage = 1; frames = 0;
            } else if (stage == 1 && mc.player != null && mc.level != null && ++frames >= 120) {
                mc.setScreen(null); GLFW.glfwFocusWindow(mc.getWindow().getWindow());
                playerId = mc.player.getId();
                originX = mc.player.getX(); originY = mc.player.getY(); originZ = mc.player.getZ();
                var recorder = ReplayModRecording.instance.getConnectionEventHandler().getPacketListener();
                var output = recorder.getClass().getDeclaredField("outputPath"); output.setAccessible(true);
                recording = ReplayMod.instance.folders.getReplayFolder().resolve(((Path)output.get(recorder)).getFileName());
                var uuid = mc.player.getUUID();
                mc.getSingleplayerServer().execute(() -> {
                    var serverPlayer = mc.getSingleplayerServer().getPlayerList().getPlayer(uuid);
                    serverPlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WIND_CHARGE, 64));
                    serverPlayer.inventoryMenu.broadcastChanges();
                });
                stage = 2; frames = 0;
            } else if (stage == 2 && ++frames >= 40) {
                check(mc.player.getMainHandItem().is(Items.WIND_CHARGE), "real inventory wind charge");
                mc.player.setXRot(90);
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                stage = 3; frames = 0;
            } else if (stage == 3 && ++frames >= 120) {
                check(gameplayExplosions > 0, "native self wind explosion arrived");
                System.out.println("WIND GAMEPLAY EFFECTS: explosionVisuals=" + visualCount() + " muting=" + SoundMuteHandler.isMuting);
                check(!SoundMuteHandler.isMuting && visualCount() == 0, "gameplay self wind is ignored");
                mc.level.disconnect(); mc.disconnect(new TitleScreen());
                stage = 4; frames = 0;
            } else if (stage == 4 && Files.isRegularFile(recording) && mc.screen instanceof TitleScreen && ++frames >= 10) {
                VisualManager.clearEverything(); SoundMuteHandler.endMuting();
                stage = 5; frames = 0;
                ReplayModReplay.instance.startReplay(recording.toFile());
            } else if (stage == 5 && mc.player instanceof CameraEntity camera && mc.level != null) {
                camera.setCameraPosition(originX, originY, originZ);
                if (replayExplosions == 0) return;
                System.out.println("WIND REPLAY EFFECTS: visuals=" + visualCount() + " muting=" + SoundMuteHandler.isMuting);
                if (Boolean.getBoolean("windSmoke.baseline")) {
                    check(SoundMuteHandler.isMuting && visualCount() > 0, "baseline reproduces ringing and dust");
                    System.out.println("WIND BASELINE PASS: reproduced replay-only self wind effects");
                    finish(0);
                }
                check(!SoundMuteHandler.isMuting && visualCount() == 0, "replay self wind is ignored");
                controls(camera);
                System.out.println("WIND PATCHED PASS: " + checks + " checks; real recorded wind and replay");
                finish(0);
            }
        } catch (Throwable failure) { failure.printStackTrace(); finish(1); }
        finally { inFrame = false; }
    }

    private static void controls(CameraEntity camera) {
        Entity originalOwner = recordedOwner;
        check(originalOwner instanceof Player && originalOwner.getId() == playerId, "recorded owner uses original player ID");
        var wind = new WindCharge(EntityType.WIND_CHARGE, camera.level());
        wind.setOwner(originalOwner);
        resetEffects();
        explode(camera, wind, WindCharge.class);
        check(visualCount() == 0 && !SoundMuteHandler.isMuting, "self comparison also works after source removal");
        check(wind.getOwner() == originalOwner, "projectile owner is not mutated");

        VisualHandlers.EXPLOSION.ignoreSelfWindCharge = false;
        explode(camera, wind, WindCharge.class);
        check(visualCount() > 0 && SoundMuteHandler.isMuting, "disabled ignore-self setting is respected");
        VisualHandlers.EXPLOSION.ignoreSelfWindCharge = true;

        resetEffects();
        var other = new RemotePlayer(Minecraft.getInstance().level, new GameProfile(UUID.randomUUID(), "Other"));
        Minecraft.getInstance().level.addEntity(other);
        wind.setOwner(other);
        explode(camera, wind, WindCharge.class);
        check(visualCount() > 0 && SoundMuteHandler.isMuting, "other player's wind effects remain");

        resetEffects();
        wind.setOwner(null);
        // setOwner(null) does not necessarily clear the projectile's UUID, so
        // use a freshly constructed ownerless wind charge for this case.
        explode(camera, new WindCharge(EntityType.WIND_CHARGE, camera.level()), WindCharge.class);
        check(visualCount() > 0 && SoundMuteHandler.isMuting, "unknown wind owner is not treated as self");

        resetEffects();
        explode(camera, null, WindCharge.class);
        check(visualCount() > 0 && SoundMuteHandler.isMuting, "missing wind source is not blanket suppressed");

        resetEffects();
        VisualHandlers.EXPLOSION.onExploded(camera, camera.position().add(0, 1, 0), 1.2f,
                Explosion.BlockInteraction.DESTROY, null, null);
        check(visualCount() > 0 && SoundMuteHandler.isMuting, "ordinary explosion effects remain");
    }

    private static void explode(Player camera, Entity source, Class<?> type) {
        VisualHandlers.EXPLOSION.onExploded(camera, camera.position().add(0, 1, 0), 1.2f,
                Explosion.BlockInteraction.TRIGGER_BLOCK, source, type);
    }

    private static void resetEffects() {
        VisualManager.clearEverything();
        for (var category : VisualCategory.values()) {
            var visuals = VisualManager.visuals(category);
            if (visuals != null) for (var visual : new ArrayList<>(visuals)) VisualManager.remove(visual);
        }
        SoundMuteHandler.endMuting();
    }

    private static int visualCount() {
        int count = 0;
        for (var category : VisualCategory.values()) {
            var visuals = VisualManager.visuals(category);
            if (visuals != null) count += (int)visuals.stream().filter(v -> v.handler == VisualHandlers.EXPLOSION).count();
        }
        return count;
    }

    private static void check(boolean result, String message) {
        checks++; if (!result) throw new AssertionError(message);
    }

    private static void finish(int code) {
        System.out.flush(); System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }
}
