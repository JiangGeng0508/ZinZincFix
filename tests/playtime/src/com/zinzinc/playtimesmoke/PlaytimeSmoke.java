// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.playtimesmoke;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.stats.Stats;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod("playtime_smoke")
public final class PlaytimeSmoke {
    private final String phase = System.getProperty("playtimeSmoke");
    private final long imported = 2_147_480_000L + 8_000;
    private Path game, saves, total;
    private String world;
    private UUID player;
    private long base, initialStat;
    private int step, frames, ticks, pauseTicks, pausedStat;

    public PlaytimeSmoke() {
        new PatchScreenChecks();
        if (phase == null) return;
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::rendered);
    }

    private void rendered(ScreenEvent.Render.Post event) {
        if (event.getScreen() instanceof SelectWorldScreen) frames++;
    }

    private void tick(ClientTickEvent.Post ignored) {
        try {
            var mc = Minecraft.getInstance();
            if (++ticks > 12000) throw new AssertionError("Timeout at step " + step);
            if (mc.getOverlay() != null) return;
            if (step == 0 && mc.screen instanceof TitleScreen) {
                game = mc.gameDirectory.toPath();
                require(Files.isRegularFile(game.resolve(".playtime-smoke")), "Isolated test directory required");
                saves = mc.getLevelSource().getBaseDir();
                total = game.resolve("data/zinzincfix/playtime.json");
                player = mc.getUser().getProfileId();
                require(ModList.get().isLoaded("worldplaytime") == !phase.equals("absent"), "WPT presence");
                step = 1;
                switch (phase) {
                    case "absent" -> create(mc, "archive");
                    case "seed" -> {
                        copyImportFixtures();
                        base = imported;
                        create(mc, "session"); // Direct entry, skipping the selector.
                    }
                    case "restore" -> {
                        base = imported + playerStat(saves.resolve("session"));
                        Files.move(saves.resolve("session"), game.resolve("backup-session"));
                        Files.move(saves.resolve("archive"), game.resolve("backup-archive"));
                        step = 3;
                        showSelector(mc);
                    }
                    default -> throw new AssertionError(phase);
                }
                return;
            }
            if (step == 1 && mc.player != null && mc.getSingleplayerServer() != null) {
                var server = mc.getSingleplayerServer();
                if (phase.equals("seed")) {
                    if (pauseTicks == 0) {
                        require(readTotal() == imported, "direct-entry seed");
                        server.execute(() -> server.tickRateManager().setTickRate(80));
                        mc.setScreen(new PauseScreen(true));
                        pauseTicks++;
                        return;
                    }
                    if (mc.screen instanceof PauseScreen) {
                        if (!server.isPaused()) return;
                        int stat = server.submit(() -> server.getPlayerList().getPlayer(player)
                                .getStats().getValue(Stats.CUSTOM, Stats.PLAY_TIME)).join();
                        if (pauseTicks == 1) pausedStat = stat;
                        require(stat == pausedStat, "paused playtime advanced");
                        if (++pauseTicks > 30) mc.setScreen(null);
                        return;
                    }
                    if (server.getTickCount() < 1300) return;
                    require(readTotal() > imported, "minute checkpoint");
                } else if (server.getTickCount() < 60) return;
                step = 2;
                mc.level.disconnect();
                mc.disconnect();
                mc.setScreen(new TitleScreen());
                return;
            }
            if (step == 2 && mc.screen instanceof TitleScreen) {
                if (!phase.equals("absent")) {
                    long played = playerStat(saves.resolve(world)) - initialStat;
                    require(played > 0 && readTotal() == base + played, "disconnect delta " + played);
                    base += played;
                }
                step = 4;
                showSelector(mc);
            } else if ((step == 3 || step == 4) && frames > 1 && mc.screen instanceof SelectWorldScreen screen) {
                verifyLabel(mc, screen);
                if (step == 3) {
                    world = "restored";
                    Path restored = Files.move(game.resolve("backup-session"), saves.resolve(world));
                    initialStat = 12;
                    writeStat(restored, player, initialStat);
                    step = 1;
                    mc.createWorldOpenFlows().openWorld(world, () -> { throw new AssertionError("restore failed"); });
                } else {
                    step = 5;
                    System.out.println("PLAYTIME PASS " + phase + " total=" + base);
                    mc.stop();
                }
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            Runtime.getRuntime().halt(1);
        }
    }

    private void copyImportFixtures() throws Exception {
        Path archive = saves.resolve("archive");
        writeStat(archive, player, 2_147_480_000L);
        writeStat(archive, UUID.randomUUID(), 8_000);
        Path duplicate = Files.createDirectory(saves.resolve("duplicate"));
        Files.copy(archive.resolve("level.dat"), duplicate.resolve("level.dat"));
        writeStat(duplicate, player, 1_000_000);
        Files.writeString(game.resolve("config/zinzincfix-playtime-exclude.txt"), "duplicate\n");
    }

    private void showSelector(Minecraft mc) {
        frames = 0;
        var screen = new SelectWorldScreen(new TitleScreen());
        mc.setScreen(screen);
        screen.resize(mc, 320, 240);
    }

    private void verifyLabel(Minecraft mc, SelectWorldScreen screen) throws Exception {
        var labels = screen.children().stream().filter(StringWidget.class::isInstance).map(StringWidget.class::cast)
                .filter(w -> w.getMessage().getContents() instanceof TranslatableContents t
                        && t.getKey().startsWith("zinzincfix.playtime.")).toList();
        if (phase.equals("absent")) {
            require(labels.isEmpty() && Files.notExists(total), "optional mod gating");
            return;
        }
        require(labels.size() == 1 && readTotal() == base, "selector total");
        var label = labels.getFirst();
        long seconds = base / 20;
        String expected = Component.translatable("zinzincfix.playtime.total",
                seconds / 3600, seconds / 60 % 60, seconds % 60).getString();
        var search = screen.children().stream().filter(EditBox.class::isInstance)
                .map(EditBox.class::cast).findFirst().orElseThrow();
        require(label.getMessage().getString().equals(expected) && !expected.contains("zinzincfix.")
                && mc.font.width(expected) <= screen.width && label.getY() >= 10
                && label.getBottom() < search.getY(), "translated header layout: " + expected);
        System.out.println("PLAYTIME SELECTOR " + expected);
    }

    private void create(Minecraft mc, String folder) {
        world = folder;
        var settings = new LevelSettings(folder, GameType.CREATIVE, false, Difficulty.PEACEFUL,
                true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(folder, settings, new WorldOptions(12345, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                        .value().createWorldDimensions(), mc.screen);
    }

    private long readTotal() throws Exception {
        return JsonParser.parseString(Files.readString(total)).getAsJsonObject().get("ticks").getAsLong();
    }

    private long playerStat(Path folder) throws Exception {
        return JsonParser.parseString(Files.readString(folder.resolve("stats/" + player + ".json")))
                .getAsJsonObject().getAsJsonObject("stats").getAsJsonObject("minecraft:custom")
                .get("minecraft:play_time").getAsLong();
    }

    private static void writeStat(Path folder, UUID id, long ticks) throws Exception {
        Path stats = Files.createDirectories(folder.resolve("stats"));
        Files.writeString(stats.resolve(id + ".json"), "{\"DataVersion\":3955,\"stats\":{\"minecraft:custom\":"
                + "{\"minecraft:play_time\":" + ticks + "}}}");
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
