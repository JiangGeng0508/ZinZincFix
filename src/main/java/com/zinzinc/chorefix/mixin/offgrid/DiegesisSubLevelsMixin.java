// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.offgrid;

import com.zinzinc.chorefix.compat.OffgridTarget;
import dev.tazer.offgrid.world.Offsets;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.pockyl.diegesis.impl.SubLevels", remap = false)
public abstract class DiegesisSubLevelsMixin {
    @Inject(method = "pose", at = @At("RETURN"), cancellable = true)
    private static void zinzincfix$composeOffset(Level level, BlockPos pos, boolean render, Matrix4d dest, CallbackInfoReturnable<Boolean> cir) {
        OffgridTarget target = OffgridTarget.current();
        Vec3 offset = target != null && target.level() == level && target.pos().equals(pos)
                ? target.offset() : Offsets.at(level, pos);
        if (offset == null || offset.lengthSqr() == 0.0) return;
        if (!cir.getReturnValue()) dest.identity();
        dest.translate(offset.x, offset.y, offset.z);
        cir.setReturnValue(true);
    }
}
