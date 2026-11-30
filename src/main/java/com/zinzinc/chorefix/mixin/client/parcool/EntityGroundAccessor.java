// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.parcool;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Entity.class)
public interface EntityGroundAccessor {
    // ParCool's onGround() also reports true during coyote time.
    @Accessor("onGround")
    boolean zinzincfix$isActuallyOnGround();
}
