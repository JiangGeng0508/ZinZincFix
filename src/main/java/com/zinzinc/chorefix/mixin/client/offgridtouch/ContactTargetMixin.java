// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgridtouch;

import com.zinzinc.chorefix.compat.OffgridContact;
import com.zinzinc.chorefix.compat.OffgridTarget;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "strm.touchnmotion.interaction.ContactTarget", remap = false)
public abstract class ContactTargetMixin implements OffgridContact {
    @Unique private int zinzincfix$layer = -1;
    @Override public int zinzincfix$layerId() { return zinzincfix$layer; }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void zinzincfix$rememberLayer(@Coerce Object space, BlockPos block, Object kind, CallbackInfo ci) {
        OffgridTarget target = OffgridTarget.current();
        if (target != null && target.overlay() != null && target.pos().equals(block)) zinzincfix$layer = target.overlay().getId();
    }

    @Inject(method = "equals", at = @At("RETURN"), cancellable = true)
    private void zinzincfix$compareLayer(Object other, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && other instanceof OffgridContact contact && contact.zinzincfix$layerId() != zinzincfix$layer) cir.setReturnValue(false);
    }

    @Inject(method = "hashCode", at = @At("RETURN"), cancellable = true)
    private void zinzincfix$hashLayer(CallbackInfoReturnable<Integer> cir) { cir.setReturnValue(31 * cir.getReturnValue() + zinzincfix$layer); }
}
