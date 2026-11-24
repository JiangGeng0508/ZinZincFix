// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.dynamicsmoke.mixin;

import com.zinzinc.dynamicsmoke.DynamicSmoke;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.lambdaurora.lambdynlights.api.item.ItemLightSources", remap = false)
public abstract class ItemLightSourcesMixin {
    @Inject(method = "load(Lnet/minecraft/server/packs/resources/ResourceManager;)V", at = @At("HEAD"))
    private static void dynamicSmoke$observeApply(ResourceManager manager, CallbackInfo ci) {
        DynamicSmoke.applies++;
        DynamicSmoke.allAppliesOnMain &= Minecraft.getInstance().isSameThread();
    }
}
