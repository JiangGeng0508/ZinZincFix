// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgridtouch;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.zinzinc.chorefix.compat.OffgridTarget;
import dev.tazer.offgrid.world.OverlayContext;
import dev.tazer.offgrid.world.OverlayHitResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "strm.touchnmotion.interaction.Visibility", remap = false)
public abstract class VisibilityMixin {
    @WrapOperation(method = "visible", at = @At(value = "INVOKE", target = "Lstrm/touchnmotion/interaction/SubLevels$Space;clip(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/ClipContext$Block;Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private static BlockHitResult zinzincfix$allLayersOcclude(@Coerce Object space, Level level, Vec3 from, Vec3 to,
            ClipContext.Block shape, Entity entity, Operation<BlockHitResult> original) {
        return OverlayContext.outside(() -> original.call(space, level, from, to, shape, entity));
    }

    @ModifyExpressionValue(method = "visible", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;equals(Ljava/lang/Object;)Z"))
    private static boolean zinzincfix$sameLayer(boolean original, @Local BlockHitResult hit) {
        OffgridTarget target = OffgridTarget.current();
        if (!original || target == null || !hit.getBlockPos().equals(target.pos())) return original;
        return target.overlay() == null ? !(hit instanceof OverlayHitResult)
                : hit instanceof OverlayHitResult layer && layer.getOverlayId() == target.overlay().getId();
    }
}
