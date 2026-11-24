// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.oreganized;

import com.zinzinc.chorefix.client.TouchNMotionLeadCompat;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = {"strm.touchnmotion.buttonpress.ButtonPress", "strm.touchnmotion.doorhold.DoorHold"}, remap = false)
public abstract class TouchNMotionLeadContactMixin {
    @Inject(method = "collect", at = @At("RETURN"))
    private void zinzincfix$bothHandsOnLead(@Coerce Object context, List<Object> candidates, CallbackInfo ci) {
        TouchNMotionLeadCompat.expand(context, candidates, this);
    }
}
