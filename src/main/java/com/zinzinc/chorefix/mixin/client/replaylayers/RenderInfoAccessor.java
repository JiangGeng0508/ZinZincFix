// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.replaylayers;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "de.johni0702.minecraft.gui.RenderInfo", remap = false)
public interface RenderInfoAccessor {
    @Accessor("layer")
    int zinzincfix$getLayer();
}
