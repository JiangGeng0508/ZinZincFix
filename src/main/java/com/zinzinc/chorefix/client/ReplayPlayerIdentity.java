// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Resolves the recorded player from the playback connection's login profile. */
public final class ReplayPlayerIdentity {
    private ReplayPlayerIdentity() {}

    public static boolean isRecordedPlayer(Player camera, Entity owner) {
        if (!(camera instanceof LocalPlayer local) || !(owner instanceof Player)
                || camera != Minecraft.getInstance().player || owner.level() != camera.level()
                || !camera.getClass().getName().equals("com.replaymod.replay.camera.CameraEntity")) return false;

        // Replay's camera has a synthetic UUID, and ReplayStudio may rewrite the
        // login entity ID to -2. The connection retains the recorded login UUID.
        var profile = local.connection.getLocalGameProfile();
        return profile != null && owner.getUUID().equals(profile.getId())
                && camera.level().getEntity(owner.getId()) == owner;
    }
}
