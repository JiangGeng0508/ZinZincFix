// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.lifecycle;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModLoader;
import net.neoforged.neoforge.client.loading.ClientModLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow private boolean gameLoadFinished;

    @Inject(method = "abortResourcePackRecovery", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$showLoadingFailure(CallbackInfo ci) {
        if (gameLoadFinished || !ModLoader.hasErrors()) return;
        // The vanilla recovery fallback opens TitleScreen without completing startup.
        // With no overlay and gameLoadFinished=false, GameRenderer draws no screen at all.
        // Use the same render gate and error-screen factory as normal startup completion.
        LogUtils.getLogger().error("ZinZincFix: resource recovery failed during mod loading; displaying the mod loading errors");
        gameLoadFinished = true;
        ((Minecraft) (Object) this).setOverlay(null);
        ClientModLoader.completeModLoading(() -> {}).run();
        ci.cancel();
    }
}
