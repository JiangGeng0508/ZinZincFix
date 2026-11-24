// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.oreganized;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "strm.touchnmotion.doorhold.DoorHold", remap = false)
public abstract class TouchNMotionLeadDoorMixin {
    @WrapOperation(method = "collect", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/properties/BlockSetType;canOpenByHand()Z"))
    private boolean zinzincfix$pushableLeadDoor(BlockSetType type, Operation<Boolean> original, @Local BlockState block) {
        // Lead doors use sustained pressure rather than the vanilla click, but
        // still have a handle. Iron doors continue to follow TNM's original rule.
        String name = block.getBlock().getClass().getName();
        return name.equals("galena.oreganized.plumbum.world.block.LeadDoorBlock")
                || name.equals("galena.oreganized.content.block.LeadDoorBlock") || original.call(type);
    }
}
