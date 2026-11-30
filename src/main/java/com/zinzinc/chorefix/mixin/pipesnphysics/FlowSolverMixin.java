// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.pipesnphysics;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.zinzinc.chorefix.compat.pipesnphysics.HosePulleyDirection;
import de.devin.pipesnphysics.engine.FlowSolver;
import de.devin.pipesnphysics.engine.Solution;
import de.devin.pipesnphysics.engine.graph.Graph;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = FlowSolver.class, remap = false)
abstract class FlowSolverMixin {
    @WrapMethod(method = "solve")
    private static Solution zinzincfix$resolveHosesForSolve(Level level, Graph graph, Operation<Solution> original) {
        return HosePulleyDirection.withPumpDirection(level, graph, () -> original.call(level, graph));
    }
}
