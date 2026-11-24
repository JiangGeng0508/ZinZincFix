// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.sodiumdynamiclights;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "toni.sodiumdynamiclights.SodiumDynamicLights", remap = false)
public abstract class SodiumDynamicLightsMixin {
    @Unique private RegisterClientReloadListenersEvent zinzincfix$reloadRegistration;

    @Shadow public abstract void onInitializeClient();

    @Inject(method = "<init>", at = @At("TAIL"))
    private void zinzincfix$registerBeforeFirstReload(IEventBus bus, ModContainer container, CallbackInfo ci) {
        bus.addListener((RegisterClientReloadListenersEvent event) -> {
            zinzincfix$reloadRegistration = event;
            try {
                // Reuse the original listener and default light handlers after
                // registry construction, before the first reload starts.
                onInitializeClient();
            } finally {
                zinzincfix$reloadRegistration = null;
            }
        });
    }

    @WrapOperation(method = "clientSetup", at = @At(value = "INVOKE",
            target = "Ltoni/sodiumdynamiclights/SodiumDynamicLights;onInitializeClient()V"), require = 1, allow = 1)
    private void zinzincfix$skipLateInitialization(@Coerce Object instance, Operation<Void> original) {
        // FMLClientSetupEvent runs in parallel with the initial resource reload.
        // Initialization now belongs to RegisterClientReloadListenersEvent.
    }

    @WrapOperation(method = "onInitializeClient", at = @At(value = "INVOKE",
            target = "Ltoni/sodiumdynamiclights/SodiumDynamicLights;registerReloadListener(Lnet/minecraft/server/packs/PackType;Lnet/minecraft/server/packs/resources/SimplePreparableReloadListener;)V"),
            require = 1, allow = 1)
    private void zinzincfix$useRegistrationEvent(PackType type, SimplePreparableReloadListener<?> listener,
                                               Operation<Void> original) {
        if (type == PackType.CLIENT_RESOURCES && zinzincfix$reloadRegistration != null) {
            zinzincfix$reloadRegistration.registerReloadListener(listener);
        } else {
            original.call(type, listener);
        }
    }
}
