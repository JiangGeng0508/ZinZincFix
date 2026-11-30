// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.slf4j.LoggerFactory;

final class DynamicWatersGeneration {
    private static final String CHUNK = "net/minecraft/world/level/chunk/ChunkAccess";
    private static final String BLOCK_WRITE = "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;";

    private DynamicWatersGeneration() {}

    static void patch(ClassNode target) {
        int writes = 0;
        for (var method : target.methods) {
            if (!isRiverWriter(target.name, method.name)) continue;
            for (var instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode call) || !call.owner.equals(CHUNK)
                        || !call.name.equals("setBlockState") || !call.desc.equals(BLOCK_WRITE)) continue;
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "com/zinzinc/chorefix/compat/DynamicWaterSources", "setGeneratedBlock",
                        "(L" + CHUNK + ";" + BLOCK_WRITE.substring(1), false));
                writes++;
            }
        }
        if (writes == 0) {
            LoggerFactory.getLogger(DynamicWatersGeneration.class).warn("No Dynamic Waters river writes found in {}", target.name);
        }
    }

    private static boolean isRiverWriter(String owner, String name) {
        return switch (owner) {
            case "com/AdamNew/dynamicwaters/HydrologyManager" -> name.equals("carveUnder");
            case "com/AdamNew/dynamicwaters/RiverFords" -> name.equals("sink");
            // Dynamic Waters injects these two writers into the terrain generator.
            default -> name.endsWith("dynamicwaters$carveAndFillRiver")
                    || name.endsWith("dynamicwaters$repairRiverAfterCarvers");
        };
    }
}
