// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgridfwa;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.zinzinc.chorefix.client.OffgridFwaCompat;
import dev.tazer.offgrid.world.Cells;
import dev.tazer.offgrid.world.Overlay;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "dev.tazer.offgrid.world.Overlays", remap = false)
public abstract class OverlaysMixin {
    @WrapMethod(method = "applyState")
    private static boolean zinzincfix$predictedAnimation(Level level, BlockPos pos, Overlay overlay,
            BlockState requested, int flags, Operation<Boolean> original) {
        if (!(level instanceof ClientLevel client)) return original.call(level, pos, overlay, requested, flags);
        var before = OffgridFwaCompat.snapshot(Cells.get(level, pos));
        boolean changed = original.call(level, pos, overlay, requested, flags);
        var after = Cells.get(level, pos);
        if (changed && after != null) OffgridFwaCompat.updated(client, pos, before, after);
        return changed;
    }
}
