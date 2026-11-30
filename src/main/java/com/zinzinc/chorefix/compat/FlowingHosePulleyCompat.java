// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import de.devin.pipesnphysics.PipesNPhysicsConfig;
import de.devin.pipesnphysics.compat.SableCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.LoggerFactory;

public final class FlowingHosePulleyCompat {
    private static final String WRAPPER = "$flowing_fluids$ff$";
    private static final String FLUID_ACCESSOR =
            "traben/flowing_fluids/mixin/mixins/create/FluidDrainingBehaviourAccessor";

    private FlowingHosePulleyCompat() {}

    public static boolean hasProjectedPipeMouth(Level world, BlockPos pos) {
        return ModList.get().isLoaded("pipesnphysics") && SableCompat.isCompanionLoaded()
                && PipesNPhysicsConfig.ENABLE_OPEN_END_WORLD_PLACEMENT.get()
                && !BlockPos.containing(SableCompat.getWorldPos(world, pos)).equals(pos);
    }

    public static boolean usesFiniteLevels(Fluid fluid) {
        try {
            Object config = ConfigAccess.CONFIG.get(null);
            return ConfigAccess.ENABLED.getBoolean(config) && !ConfigAccess.INFINITE_PIPES.getBoolean(config)
                    && (boolean) ConfigAccess.ALLOWS_FLUID.invoke(config, fluid);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not read Flowing Fluids configuration", failure);
        }
    }

    // Resolve lazily so the optional mod need not be loaded during mixin preparation.
    private static final class ConfigAccess {
        private static final Field CONFIG;
        private static final Field ENABLED;
        private static final Field INFINITE_PIPES;
        private static final Method ALLOWS_FLUID;

        static {
            try {
                CONFIG = Class.forName("traben.flowing_fluids.FlowingFluids").getField("config");
                Class<?> type = CONFIG.getType();
                ENABLED = type.getField("enableMod");
                INFINITE_PIPES = type.getField("create_infinitePipes");
                ALLOWS_FLUID = type.getMethod("isFluidAllowed", Fluid.class);
            } catch (ReflectiveOperationException failure) {
                throw new ExceptionInInitializerError(failure);
            }
        }
    }

    static void patch(ClassNode handler) {
        boolean fill = false;
        int drain = 0;
        for (MethodNode method : handler.methods) {
            if (method.name.endsWith(WRAPPER + "modifyWaterPlacing")) {
                fill = useCreateDeposit(method);
            } else if (method.name.endsWith(WRAPPER + "modifyWaterRemoval1")) {
                drain = refreshFluidType(method);
            }
        }
        if (!fill || drain != 2) {
            LoggerFactory.getLogger(FlowingHosePulleyCompat.class)
                    .warn("Could not patch all Flowing Fluids hose pulley hooks (deposit: {}, drain checks: {})", fill, drain);
        }
    }

    private static boolean useCreateDeposit(MethodNode method) {
        for (var instruction : method.instructions) {
            if (!(instruction instanceof FieldInsnNode field) || field.getOpcode() != Opcodes.GETFIELD
                    || !field.owner.equals("traben/flowing_fluids/config/FFConfig")
                    || !field.name.equals("enableMod") || !field.desc.equals("Z")) continue;
            // The wrapper writes below the tip even during simulation. Its fallback
            // uses Create's safe placement and retains full-bucket accounting.
            replaceRead(method, field, Opcodes.ICONST_0);
            return true;
        }
        return false;
    }

    private static int refreshFluidType(MethodNode method) {
        int reads = 0;
        for (var instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode call) || !call.owner.equals(FLUID_ACCESSOR)
                    || !call.name.equals("ff$getFluid") || !call.desc.equals("()Lnet/minecraft/world/level/material/Fluid;")) {
                continue;
            }
            // Read the live tip and refresh the cache before the separate removal
            // wrapper consumes any fluid. The old cache may still contain EMPTY.
            replaceRead(method, call, Opcodes.ACONST_NULL);
            reads++;
        }
        return reads;
    }

    private static void replaceRead(MethodNode method, AbstractInsnNode read, int replacement) {
        method.instructions.insertBefore(read, new InsnNode(Opcodes.POP));
        method.instructions.set(read, new InsnNode(replacement));
    }
}
