package com.zinzinc.chorefix.client;

import net.minecraft.world.entity.Entity;

public final class TimeScaleEmfCompat {
    private TimeScaleEmfCompat() {}

    public static Entity entityOrNull(Object emfEntity) {
        // EMF also supplies block entities to the same animation API.
        // TimeScaleLib's existing null path uses the original block partial tick.
        return emfEntity instanceof Entity entity ? entity : null;
    }
}
