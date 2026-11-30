// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.pipesnphysics;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.zinzinc.chorefix.compat.pipesnphysics.HosePulleyDirection;
import de.devin.pipesnphysics.engine.PipeFlowExecutor;
import de.devin.pipesnphysics.engine.Solution;
import de.devin.pipesnphysics.engine.graph.Graph;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = PipeFlowExecutor.class, remap = false)
abstract class PipeFlowExecutorMixin {
    @WrapMethod(method = "run")
    private static PipeFlowExecutor.Actuals zinzincfix$resolveHosesForTransfer(
            Level level, Graph graph, Solution solution, Operation<PipeFlowExecutor.Actuals> original) {
        return HosePulleyDirection.withPumpDirection(level, graph, () -> original.call(level, graph, solution));
    }
}
