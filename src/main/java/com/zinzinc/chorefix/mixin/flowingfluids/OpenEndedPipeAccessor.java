// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.flowingfluids;

import com.simibubi.create.content.fluids.OpenEndedPipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = OpenEndedPipe.class, remap = false)
public interface OpenEndedPipeAccessor {
    @Accessor("wasPulling")
    void zinzincfix$setPulling(boolean pulling);
}
