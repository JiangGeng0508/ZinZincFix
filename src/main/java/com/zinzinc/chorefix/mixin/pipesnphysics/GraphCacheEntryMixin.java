// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.pipesnphysics;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(targets = "de.devin.pipesnphysics.engine.graph.GraphCache$Entry", remap = false)
abstract class GraphCacheEntryMixin {
    @ModifyConstant(method = "ttl()I", constant = @Constant(intValue = 4), allow = 1)
    private int zinzincfix$extendActiveGraphTtl(int original) {
        return 20;
    }
}
