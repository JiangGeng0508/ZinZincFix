// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.seamless;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.minenash.seamless_loading_screen.OnLeaveHelper", remap = false)
public abstract class OnLeaveHelperMixin {
    @WrapOperation(method = "takeScreenShot", at = @At(value = "INVOKE", target = "Ljava/lang/Runnable;run()V"))
    private static void zinzincfix$finishOutsideRender(Runnable action, Operation<Void> original) {
        // tell() always queues, including on the client thread. execute() would
        // run immediately and let Panorama start a nested GPU-profiled frame.
        // Capture this callback before Seamless clears its onceFinished field.
        Minecraft.getInstance().tell(() -> original.call(action));
    }
}
