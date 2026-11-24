// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.lifecycle;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.zinzinc.chorefix.client.LoadingGuardEventBus;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = NeoForge.class, remap = false)
public abstract class NeoForgeMixin {
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/bus/api/BusBuilder;build()Lnet/neoforged/bus/api/IEventBus;"))
    private static IEventBus zinzincfix$guardFailedLoading(IEventBus bus) {
        return new LoadingGuardEventBus(bus);
    }
}
