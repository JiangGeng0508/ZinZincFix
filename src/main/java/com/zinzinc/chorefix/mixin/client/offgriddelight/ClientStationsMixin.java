// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgriddelight;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.pockyl.diegesis.api.station.StationType;
import com.pockyl.diegesis.impl.client.ClientStation;
import com.zinzinc.chorefix.compat.OffgridStation;
import com.zinzinc.chorefix.compat.OffgridTarget;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.pockyl.diegesis.impl.client.ClientStations", remap = false)
public abstract class ClientStationsMixin {
    @Shadow @Final private Map<BlockPos, ClientStation> stations;

    @WrapMethod(method = "getOrCreate")
    private ClientStation zinzincfix$bindLayer(StationType type, BlockPos pos, Direction facing, Operation<ClientStation> original) {
        var level = Minecraft.getInstance().level;
        OffgridTarget target = level == null ? null : OffgridStation.find(level, pos, type);
        ClientStation cached = stations.get(pos);
        OffgridTarget prior = OffgridStation.target(cached);
        if (prior != null && target != null && !prior.same(target) && !cached.isFocused() && !cached.isInSession()) stations.remove(pos);
        return OffgridTarget.call(target, () -> original.call(type, pos, facing));
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState zinzincfix$checkLayer(BlockState original, @Local ClientStation station) {
        OffgridTarget target = OffgridStation.target(station);
        return target == null ? original : target.state();
    }
}
