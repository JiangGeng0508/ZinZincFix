// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.garnished;

import com.zinzinc.chorefix.client.GarnishedLeafFaces;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.class)
public abstract class GarnishedLeavesCullingMixin {
    @Inject(method = "skipRendering", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$hideCanopyInterior(BlockState state, BlockState neighbor, Direction direction,
            CallbackInfoReturnable<Boolean> cir) {
        // Sodium's Fancy LeavesBlock path delegates here as well. Only the
        // neighboring face is hidden; free-standing leaf faces remain visible.
        if (GarnishedLeafFaces.shareCanopy(state, neighbor)) cir.setReturnValue(true);
    }
}
