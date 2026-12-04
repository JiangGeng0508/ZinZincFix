// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgridfwa;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.zinzinc.chorefix.client.OffgridFwaCompat;
import fr.madu59.fwa.anims.Animation;
import fr.madu59.fwa.rendering.AnimationRenderingContext;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "fr.madu59.fwa.FancyWorldAnimationsClient", remap = false)
public abstract class FancyWorldAnimationsMixin {
    @WrapMethod(method = "render")
    private static void zinzincfix$renderLayers(AnimationRenderingContext context, Operation<Void> original) {
        original.call(context);
        OffgridFwaCompat.renderLayers(Minecraft.getInstance().level, () -> original.call(context));
    }

    @Inject(method = "renderAnimation", at = @At(value = "INVOKE", target = "Lfr/madu59/fwa/anims/Animation;render(Lfr/madu59/fwa/rendering/AnimationRenderingContext;)V"))
    private static void zinzincfix$offsetAnimation(Animation animation, AnimationRenderingContext context, CallbackInfo ci) {
        var target = OffgridFwaCompat.current();
        if (target != null && target.pos().equals(animation.getPos())) {
            var offset = target.offset();
            context.getPoseStack().translate(offset.x, offset.y, offset.z);
        } else {
            var level = Minecraft.getInstance().level;
            var offset = level == null ? null : dev.tazer.offgrid.world.Offsets.at(level, animation.getPos());
            if (offset != null) context.getPoseStack().translate(offset.x, offset.y, offset.z);
        }
    }
}
