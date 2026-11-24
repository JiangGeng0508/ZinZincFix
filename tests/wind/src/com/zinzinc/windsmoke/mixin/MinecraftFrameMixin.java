// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.windsmoke.mixin;

import com.zinzinc.windsmoke.WindSmoke;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftFrameMixin {
    @Inject(method = "runTick", at = @At("RETURN"))
    private void windSmoke$frame(boolean renderLevel, CallbackInfo ci) { WindSmoke.frame(); }
}
