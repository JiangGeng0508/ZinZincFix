// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.offgrid;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.zinzinc.chorefix.compat.OffgridStation;
import com.zinzinc.chorefix.compat.OffgridTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.pockyl.diegesis.impl.server.ActiveStation", remap = false)
public abstract class ActiveStationMixin implements OffgridStation {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private BlockPos pos;
    @Unique private OffgridTarget zinzincfix$layer;
    @Override public OffgridTarget zinzincfix$target() { return zinzincfix$layer; }
    @Override public void zinzincfix$target(OffgridTarget target) { zinzincfix$layer = target; }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void zinzincfix$rememberLayer(CallbackInfo ci) { zinzincfix$layer = OffgridTarget.at(level, pos); }

    @Inject(method = "blockState", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$layerState(CallbackInfoReturnable<BlockState> cir) {
        if (zinzincfix$layer != null) cir.setReturnValue(zinzincfix$layer.state());
    }

    @WrapMethod(method = {"tick", "flush", "end"})
    private void zinzincfix$stationWork(Operation<Void> original) {
        OffgridTarget.run(zinzincfix$layer, () -> original.call());
    }

    @WrapMethod(method = "canStay")
    private boolean zinzincfix$stillSameLayer(ServerPlayer player, Operation<Boolean> original) {
        return (zinzincfix$layer == null || zinzincfix$layer.valid())
                && OffgridTarget.call(zinzincfix$layer, () -> original.call(player));
    }
}
