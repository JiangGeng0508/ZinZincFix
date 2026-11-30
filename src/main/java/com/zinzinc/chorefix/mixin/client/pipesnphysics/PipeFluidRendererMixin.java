// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.pipesnphysics;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.function.BooleanSupplier;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "de.devin.pipesnphysics.client.render.PipeFluidRenderer", remap = false)
abstract class PipeFluidRendererMixin {
    @Unique
    private static final BooleanSupplier ZINZINCFIX_SHADER_PACK_ACTIVE = zinzincfix$findShaderPackCheck();

    @ModifyExpressionValue(method = "onRenderLevel", at = @At(value = "FIELD",
            target = "Lnet/neoforged/neoforge/client/event/RenderLevelStageEvent$Stage;AFTER_TRANSLUCENT_BLOCKS:Lnet/neoforged/neoforge/client/event/RenderLevelStageEvent$Stage;"))
    private static Stage zinzincfix$drawFluidBeforeGlass(Stage original) {
        // Submit the pipe contents before translucent terrain can occlude the interior.
        return ZINZINCFIX_SHADER_PACK_ACTIVE.getAsBoolean() ? original : Stage.AFTER_BLOCK_ENTITIES;
    }

    @Unique
    private static BooleanSupplier zinzincfix$findShaderPackCheck() {
        if (!ModList.get().isLoaded("iris")) return () -> false;
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var instance = api.getMethod("getInstance").invoke(null);
            var isActive = api.getMethod("isShaderPackInUse");
            return () -> {
                try {
                    return Boolean.TRUE.equals(isActive.invoke(instance));
                } catch (ReflectiveOperationException failure) {
                    return true;
                }
            };
        } catch (ReflectiveOperationException | LinkageError failure) {
            return () -> true;
        }
    }
}
