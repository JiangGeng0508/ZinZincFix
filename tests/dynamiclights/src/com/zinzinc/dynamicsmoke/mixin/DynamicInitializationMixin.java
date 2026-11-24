// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.dynamicsmoke.mixin;

import com.zinzinc.dynamicsmoke.DynamicSmoke;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "toni.sodiumdynamiclights.SodiumDynamicLights", remap = false)
public abstract class DynamicInitializationMixin {
    @Inject(method = "onInitializeClient", at = @At("HEAD"))
    private void dynamicSmoke$observeInitialization(CallbackInfo ci) {
        DynamicSmoke.initializations++;
        DynamicSmoke.initOnMain = Minecraft.getInstance().isSameThread();
    }

    @Inject(method = "registerClient", at = @At("HEAD"))
    private static void dynamicSmoke$observeLateRegistration(PreparableReloadListener listener, CallbackInfo ci) {
        DynamicSmoke.lateRegistrations++;
        if (!Minecraft.getInstance().isSameThread()) DynamicSmoke.wrongThreadRegistrations++;
    }
}
