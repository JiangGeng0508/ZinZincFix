// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.dynamicwaters;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "mod.bluestaggo.modernerbeta.level.chunk.ModernBetaChunkGenerator", remap = false)
abstract class ModernBetaGenerationMixin {}
