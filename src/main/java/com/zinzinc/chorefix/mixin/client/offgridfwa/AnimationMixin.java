// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgridfwa;

import com.zinzinc.chorefix.client.OffgridFwaCompat;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import dev.tazer.offgrid.world.Offsets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "fr.madu59.fwa.anims.Animation", remap = false)
public abstract class AnimationMixin {
    @Shadow @Final protected BlockPos position;
    @Inject(method = "getBoundingBox", at = @At("RETURN"), cancellable = true)
    private void zinzincfix$offsetBounds(CallbackInfoReturnable<AABB> cir) {
        var target = OffgridFwaCompat.current();
        var level = Minecraft.getInstance().level;
        var offset = target != null ? target.offset() : level == null ? null : Offsets.at(level, position);
        if (offset != null) cir.setReturnValue(cir.getReturnValue().move(offset));
    }
}
