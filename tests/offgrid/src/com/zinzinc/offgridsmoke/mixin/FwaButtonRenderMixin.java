// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.offgridsmoke.mixin;

import com.zinzinc.offgridsmoke.OffgridChecks;
import fr.madu59.fwa.anims.Animation;
import fr.madu59.fwa.rendering.AnimationRenderingContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "fr.madu59.fwa.anims.ButtonAnimation", remap = false)
public abstract class FwaButtonRenderMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void offgridSmoke$rendered(AnimationRenderingContext context, CallbackInfo ci) {
        OffgridChecks.rendered((Animation)(Object)this, context);
    }
}
