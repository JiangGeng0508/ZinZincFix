// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;

public final class ParCoolFirstPersonHands {
    private static final ThreadLocal<LocalPlayer> RENDERED_PLAYER = new ThreadLocal<>();

    private ParCoolFirstPersonHands() {}

    public static boolean isRendering(Player player) {
        return player instanceof LocalPlayer && RENDERED_PLAYER.get() == player;
    }

    public static void render(LocalPlayer player, Runnable renderHands) {
        LocalPlayer previous = RENDERED_PLAYER.get();
        RENDERED_PLAYER.set(player);
        try {
            renderHands.run();
        } finally {
            if (previous == null) RENDERED_PLAYER.remove();
            else RENDERED_PLAYER.set(previous);
        }
    }
}
