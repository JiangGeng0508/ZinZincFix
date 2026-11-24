// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.animationsmoke.mixin;

import com.zinzinc.animationsmoke.ClientChecks;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerHandMixin {
    @Inject(method = {"renderRightHand", "renderLeftHand"}, at = @At("HEAD"))
    private void animationSmoke$countHands(CallbackInfo ci) {
        if (ClientChecks.countHands) ClientChecks.nativeHands++;
    }
}
