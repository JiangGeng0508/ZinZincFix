// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Reuses the transformed renderer's Sable rain column, including moving roofs. */
public final class PhysicalRainShelter {
    private PhysicalRainShelter() {}

    public static boolean exposed(Level level, BlockPos pos) {
        try {
            int height = (int) HeightMethod.INSTANCE.invoke(null, level, pos.getX(), 1, pos.getZ());
            return height <= pos.getY();
        } catch (IllegalAccessException | InvocationTargetException failure) {
            throw new IllegalStateException("Could not query Sable's rain shelter height", failure);
        }
    }

    private static final class HeightMethod {
        private static final Method INSTANCE = find();

        private static Method find() {
            try {
                Method method = LevelRenderer.class.getDeclaredMethod("sable$getSubLevelHeight",
                        Level.class, int.class, int.class, int.class);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException failure) {
                throw new IllegalStateException("Unsupported Sable rain shelter API", failure);
            }
        }
    }
}
