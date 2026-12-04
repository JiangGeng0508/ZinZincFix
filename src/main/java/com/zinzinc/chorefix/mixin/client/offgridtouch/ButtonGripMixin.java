// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgridtouch;

import com.zinzinc.chorefix.compat.OffgridTarget;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "strm.touchnmotion.buttonpress.ButtonPress", remap = false)
public abstract class ButtonGripMixin {
    @Inject(method = "localGrip", at = @At("RETURN"), cancellable = true)
    private static void zinzincfix$offsetGrip(AbstractClientPlayer player, BlockPos pos, BlockState block, CallbackInfoReturnable<Vec3> cir) {
        OffgridTarget target = OffgridTarget.current();
        // Offgrid scopes expose unshifted shapes, including a selected host.
        if (target != null && target.level() == player.level() && target.pos().equals(pos))
            cir.setReturnValue(cir.getReturnValue().add(target.offset()));
    }
}
