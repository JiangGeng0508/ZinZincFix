// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.ragdollsmoke.mixin;
import com.zinzinc.ragdollsmoke.NativeEyeRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets = "com.zinzinc.chorefix.client.EmfRagdollEyes$MouthCube", remap = false)
public abstract class MouthCubeMixin {
    @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
    private void mouth$hideForControl(CallbackInfo ci) { if (NativeEyeRender.hideMouth) ci.cancel(); }
}
