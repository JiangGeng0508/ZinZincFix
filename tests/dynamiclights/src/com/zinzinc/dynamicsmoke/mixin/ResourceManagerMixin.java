// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.dynamicsmoke.mixin;

import com.zinzinc.dynamicsmoke.DynamicSmoke;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ReloadableResourceManager.class)
public abstract class ResourceManagerMixin {
    @Inject(method = "registerReloadListener", at = @At("HEAD"))
    private void dynamicSmoke$observeListener(PreparableReloadListener listener, CallbackInfo ci) {
        if (listener.getClass().getName().equals("toni.sodiumdynamiclights.SodiumDynamicLights$1")) {
            DynamicSmoke.listeners++;
            DynamicSmoke.allListenerAddsOnMain &= Minecraft.getInstance().isSameThread();
        }
    }
}
