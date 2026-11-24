// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.particular;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "com.leclowndu93150.particular.ParticularConfig", remap = false)
public interface ParticularConfigAccessor {
    @Accessor("COMMON_SPEC")
    static ModConfigSpec zinzincfix$getCommonSpec() {
        throw new AssertionError();
    }
}
