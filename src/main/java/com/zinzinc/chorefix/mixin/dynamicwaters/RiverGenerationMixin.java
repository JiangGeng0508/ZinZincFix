// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.dynamicwaters;

import org.spongepowered.asm.mixin.Mixin;

@Mixin(targets = {
        "net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator",
        "com.AdamNew.dynamicwaters.HydrologyManager",
        "com.AdamNew.dynamicwaters.RiverFords"
}, remap = false)
abstract class RiverGenerationMixin {
    // The plugin wraps Dynamic Waters' block writes after its worldgen mixins have been applied.
}
