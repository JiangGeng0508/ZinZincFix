// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client.playtime;

import com.zinzinc.chorefix.config.ActivePatches;
import com.zinzinc.chorefix.config.Patch;
import com.zinzinc.chorefix.ZinZincFix;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = ZinZincFix.MODID, value = Dist.CLIENT)
public final class InstancePlayTime {
    private static PlayTimeStore store;
    // Only the integrated server thread accesses session state.
    private static final Map<UUID, Integer> previous = new HashMap<>();
    private static IntegratedServer server;

    private InstancePlayTime() {}

    private static synchronized PlayTimeStore store() {
        if (store == null) {
            var client = Minecraft.getInstance();
            store = new PlayTimeStore(client.gameDirectory.toPath(), client.getLevelSource().getBaseDir());
        }
        return store;
    }

    private static long open() {
        try {
            return store().open();
        } catch (IOException failure) {
            ZinZincFix.LOGGER.error("Could not load instance playtime", failure);
            return -1;
        }
    }

    public static Component label() {
        long ticks = open();
        if (ticks < 0) return Component.translatable("zinzincfix.playtime.unavailable");
        long seconds = ticks / 20;
        return Component.translatable("zinzincfix.playtime.total", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }

    @SubscribeEvent
    public static void starting(ServerAboutToStartEvent event) {
        if (!(event.getServer() instanceof IntegratedServer integrated)
                || !ActivePatches.enabled(Patch.WORLD_PLAY_TIME) || !ModList.get().isLoaded("worldplaytime")) return;
        open(); // Also covers Quick Play and creating the first world without visiting the selector.
        server = integrated;
        previous.clear();
    }

    @SubscribeEvent
    public static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && server != null && player.getServer() == server) {
            previous.put(player.getUUID(), ticks(player));
        }
    }

    private static int ticks(ServerPlayer player) {
        return player.getStats().getValue(Stats.CUSTOM, Stats.PLAY_TIME);
    }

    private static long elapsed(ServerPlayer player) {
        int value = ticks(player);
        Integer last = previous.replace(player.getUUID(), value);
        return last == null ? 0 : Math.max(0L, (long) value - last);
    }

    private static void checkpoint(long elapsed) {
        try {
            store().checkpoint(elapsed);
        } catch (IOException failure) {
            ZinZincFix.LOGGER.error("Could not save instance playtime, will retry on the next checkpoint", failure);
        }
    }

    private static void checkpointPlayers() {
        long elapsed = 0;
        for (var player : server.getPlayerList().getPlayers()) elapsed += elapsed(player);
        checkpoint(elapsed);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer() == server && server.getTickCount() % 1200 == 0) checkpointPlayers();
    }

    @SubscribeEvent
    public static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && server != null && player.getServer() == server) {
            checkpoint(elapsed(player));
            previous.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        if (event.getServer() == server) checkpointPlayers();
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        if (event.getServer() != server) return;
        checkpoint(0);
        previous.clear();
        server = null;
    }
}
