// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.oreganized;

import com.zinzinc.chorefix.compat.OreganizedAnimationCompat;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "galena.oreganized.plumbum.client.render.PushingRenderer", remap = false)
public abstract class OreganizedPushingRendererMixin {
    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private static void zinzincfix$renderPushingHandsOnce(RenderHandEvent event, CallbackInfo ci) {
        // The main-hand event already draws both arms. An occupied offhand can emit
        // another event; suppress both the duplicate pair and the normal offhand.
        if (event.getHand() == InteractionHand.OFF_HAND
                && OreganizedAnimationCompat.isLocalPlayerPushing()) {
            event.setCanceled(true);
            ci.cancel();
        }
    }
}
