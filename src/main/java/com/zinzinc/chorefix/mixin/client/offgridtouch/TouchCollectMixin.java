// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgridtouch;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.zinzinc.chorefix.client.OffgridTouchCompat;
import com.zinzinc.chorefix.compat.OffgridTarget;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = {"strm.touchnmotion.buttonpress.ButtonPress", "strm.touchnmotion.doorhold.DoorHold"}, remap = false)
public abstract class TouchCollectMixin {
    @WrapMethod(method = "collect")
    private void zinzincfix$collectLayer(@Coerce Object context, List<Object> out, Operation<Void> original) {
        boolean buttons = getClass().getName().endsWith("ButtonPress");
        OffgridTarget.run(OffgridTouchCompat.target(context, buttons), () -> original.call(context, out));
    }
}
