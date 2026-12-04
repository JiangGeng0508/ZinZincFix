// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgriddelight;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.pockyl.diegesis.impl.action.StationAction;
import com.zinzinc.chorefix.compat.OffgridStation;
import com.zinzinc.chorefix.compat.OffgridTarget;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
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
@Mixin(targets = "com.pockyl.diegesis.impl.client.ClientStation", remap = false)
public abstract class ClientStationMixin implements OffgridStation {
    @Shadow @Final private ClientLevel level;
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

    @WrapMethod(method = "fire")
    private void zinzincfix$behaviorOnLayer(Runnable callback, Operation<Void> original) {
        OffgridTarget.run(zinzincfix$layer, () -> original.call(callback));
    }

    @WrapMethod(method = "perform")
    private boolean zinzincfix$actionOnLayer(StationAction action, Operation<Boolean> original) {
        return OffgridTarget.call(zinzincfix$layer, () -> original.call(action));
    }

    @WrapMethod(method = "toWorld")
    private Vec3 zinzincfix$pointOnLayer(float x, float y, float z, Operation<Vec3> original) {
        return OffgridTarget.call(zinzincfix$layer, () -> original.call(x, y, z));
    }

    @WrapMethod(method = "blockToWorld")
    private Matrix4d zinzincfix$modelOnLayer(Matrix4d dest, Operation<Matrix4d> original) {
        return OffgridTarget.call(zinzincfix$layer, () -> original.call(dest));
    }

    @WrapMethod(method = "center")
    private Vec3 zinzincfix$centerOnLayer(Operation<Vec3> original) {
        return OffgridTarget.call(zinzincfix$layer, () -> original.call());
    }
}
