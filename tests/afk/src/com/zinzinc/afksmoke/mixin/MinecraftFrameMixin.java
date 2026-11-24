// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.afksmoke.mixin;

import com.zinzinc.afksmoke.AfkEntrypoint;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftFrameMixin {
    @Inject(method = "runTick", at = @At("RETURN"))
    private void afkSmoke$frame(boolean renderLevel, CallbackInfo ci) { AfkEntrypoint.frame(); }
}
