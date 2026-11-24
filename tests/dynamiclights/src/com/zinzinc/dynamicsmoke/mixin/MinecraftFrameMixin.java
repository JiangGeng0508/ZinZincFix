// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.dynamicsmoke.mixin;

import com.zinzinc.dynamicsmoke.DynamicSmoke;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftFrameMixin {
    @Inject(method = "runTick", at = @At("TAIL"))
    private void dynamicSmoke$check(boolean render, CallbackInfo ci) { DynamicSmoke.afterFrame(); }
}
