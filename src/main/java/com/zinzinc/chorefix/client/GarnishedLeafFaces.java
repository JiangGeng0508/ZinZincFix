// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class GarnishedLeafFaces {
    private GarnishedLeafFaces() {}

    public static boolean shareCanopy(BlockState first, BlockState second) {
        if (!(first.getBlock() instanceof LeavesBlock) || !(second.getBlock() instanceof LeavesBlock)) return false;
        ResourceLocation firstId = BuiltInRegistries.BLOCK.getKey(first.getBlock());
        ResourceLocation secondId = BuiltInRegistries.BLOCK.getKey(second.getBlock());
        if (firstId == null || secondId == null
                || !(firstId.getNamespace().equals("creategarnished") || secondId.getNamespace().equals("creategarnished"))) return false;
        int group = group(firstId);
        return group != 0 && group == group(secondId);
    }

    private static int group(ResourceLocation id) {
        if (id.getNamespace().equals("minecraft")) {
            return switch (id.getPath()) {
                case "oak_leaves" -> 1;
                case "birch_leaves" -> 2;
                case "spruce_leaves" -> 3;
                default -> 0;
            };
        }
        if (!id.getNamespace().equals("creategarnished")) return 0;
        return switch (id.getPath()) {
            case "chestnut_leaves" -> 1;
            case "hazelnut_leaves" -> 2;
            case "pine_nut_leaves" -> 3;
            case "almond_leaves", "blossoming_almond_leaves" -> 4;
            default -> 0;
        };
    }
}
