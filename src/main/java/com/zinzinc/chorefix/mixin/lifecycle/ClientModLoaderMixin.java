// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.lifecycle;

import com.zinzinc.chorefix.client.LoadingGuardEventBus;
import net.neoforged.neoforge.client.loading.ClientModLoader;
import net.neoforged.neoforge.common.NeoForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ClientModLoader.class, remap = false)
public abstract class ClientModLoaderMixin {
    @Inject(method = "completeModLoading", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/bus/api/IEventBus;start()V"))
    private static void zinzincfix$finishLoading(Runnable initialScreens, CallbackInfoReturnable<Runnable> cir) {
        if (NeoForge.EVENT_BUS instanceof LoadingGuardEventBus guard) guard.finishLoading();
    }
}
