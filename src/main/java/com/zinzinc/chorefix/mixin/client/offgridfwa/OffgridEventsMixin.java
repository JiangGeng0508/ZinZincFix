// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgridfwa;

import com.zinzinc.chorefix.client.OffgridFwaCompat;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.tazer.offgrid.world.OffgridEvents", remap = false)
public abstract class OffgridEventsMixin {
    @Inject(method = "onLevelUnload", at = @At("RETURN"))
    private static void zinzincfix$releaseLayers(Level level, CallbackInfo ci) { OffgridFwaCompat.unload(level); }
}
