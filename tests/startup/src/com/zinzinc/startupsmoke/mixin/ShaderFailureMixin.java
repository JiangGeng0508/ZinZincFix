// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.startupsmoke.mixin;

import com.zinzinc.startupsmoke.StartupSmoke;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class ShaderFailureMixin {
    @Inject(method = "reloadShaders", at = @At("TAIL"))
    private void startupSmoke$missingModShader(ResourceProvider resources, CallbackInfo ci) {
        if (Boolean.getBoolean("startupSmoke.reloadFailure")) {
            StartupSmoke.shaderFailures++;
            throw new IllegalStateException("STARTUP SMOKE: missing mod shader after vanilla shaders loaded");
        }
    }
}
