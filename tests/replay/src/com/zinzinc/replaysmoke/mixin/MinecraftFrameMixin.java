// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.replaysmoke.mixin;

import com.zinzinc.replaysmoke.ReplaySmoke;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftFrameMixin {
    @Inject(method = "runTick", at = @At("TAIL"))
    private void replaySmoke$check(boolean render, CallbackInfo ci) { ReplaySmoke.afterFrame(); }
}
