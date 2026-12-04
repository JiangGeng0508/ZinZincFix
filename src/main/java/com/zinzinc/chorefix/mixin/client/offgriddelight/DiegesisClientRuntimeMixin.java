// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgriddelight;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.zinzinc.chorefix.compat.OffgridTarget;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "com.pockyl.diegesis.impl.client.DiegesisClientRuntime", remap = false)
public abstract class DiegesisClientRuntimeMixin {
    @WrapMethod(method = {"beforeUseBlock", "onUseBlock"})
    private static InteractionResult zinzincfix$useHitLayer(LocalPlayer player, InteractionHand hand,
            BlockHitResult hit, Operation<InteractionResult> original) {
        return OffgridTarget.call(OffgridTarget.hit(player.level(), hit), () -> original.call(player, hand, hit));
    }
}
