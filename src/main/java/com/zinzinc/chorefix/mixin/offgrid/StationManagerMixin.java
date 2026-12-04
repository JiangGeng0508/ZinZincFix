// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.offgrid;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.impl.network.Packets;
import com.zinzinc.chorefix.compat.OffgridStation;
import com.zinzinc.chorefix.compat.OffgridTarget;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "com.pockyl.diegesis.impl.server.StationManager", remap = false)
public abstract class StationManagerMixin {
    @Shadow @Final private Map<UUID, ?> byPlayer;
    @Shadow public abstract Optional<StationContext> active(ServerLevel level, BlockPos pos);

    @WrapMethod(method = "openWithoutChannelCheck")
    private boolean zinzincfix$openLayer(ServerPlayer player, BlockPos pos, Operation<Boolean> original) {
        OffgridTarget target = OffgridTarget.hit(player.level(), player.pick(player.blockInteractionRange(), 1.0F, false));
        if (target == null || !target.pos().equals(pos)) target = OffgridTarget.at(player.level(), pos);
        OffgridTarget prior = OffgridStation.target(active(player.serverLevel(), pos).orElse(null));
        // The framework has one session slot per cell. Never merge different
        // layers into the same inventory/session.
        if (prior != null && !prior.same(target)) return false;
        return OffgridTarget.call(target, () -> original.call(player, pos));
    }

    @WrapMethod(method = "handle")
    private void zinzincfix$sessionPacket(ServerPlayer player, Packets.ClientPacket packet, Operation<Void> original) {
        OffgridTarget.run(OffgridStation.target(byPlayer.get(player.getUUID())), () -> original.call(player, packet));
    }

    @WrapMethod(method = "close")
    private void zinzincfix$closeLayer(ServerPlayer player, boolean notify, Operation<Void> original) {
        OffgridTarget.run(OffgridStation.target(byPlayer.get(player.getUUID())), () -> original.call(player, notify));
    }
}
