// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.ragdollsmoke.mixin;
import com.zinzinc.ragdollsmoke.NativeEyeRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "com.zinzinc.chorefix.client.EmfRagdollEyes$EyeCube", remap = false)
public abstract class EyeCubeMixin {
    @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
    private void eyes$hideForControl(CallbackInfo ci) {
        if (NativeEyeRender.hideEyes && !getClass().getSimpleName().equals("MouthCube")) ci.cancel();
    }
}
