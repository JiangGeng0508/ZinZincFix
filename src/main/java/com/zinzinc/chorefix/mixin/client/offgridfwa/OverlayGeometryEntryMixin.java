// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgridfwa;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.zinzinc.chorefix.compat.OffgridTarget;
import dev.tazer.offgrid.world.Overlay;
import fr.madu59.fwa.FancyWorldAnimationsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "dev.tazer.offgrid.client.OverlayGeometry$Entry", remap = false)
public abstract class OverlayGeometryEntryMixin {
    @Shadow public abstract BlockPos host();
    @Shadow public abstract Overlay overlay();

    @WrapMethod(method = "view")
    private void zinzincfix$hideOnlyAnimatedLayer(Runnable action, Operation<Void> original) {
        var level = Minecraft.getInstance().level;
        if (level == null) { original.call(action); return; }
        var target = new OffgridTarget(level, host(), overlay(), overlay().getState().getBlock());
        target.run(() -> {
            if (!FancyWorldAnimationsClient.shouldCancelBlockRendering(host())) original.call(action);
        });
    }
}
