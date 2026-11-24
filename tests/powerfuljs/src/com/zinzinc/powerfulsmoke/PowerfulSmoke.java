// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.powerfulsmoke;

import java.util.List;
import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.client.gui.LoadingErrorScreen;

@Mod("powerful_smoke")
public final class PowerfulSmoke {
    public PowerfulSmoke(IEventBus bus) {
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            try {
                String mode = System.getProperty("powerfulSmoke.mode");
                if (Boolean.getBoolean("powerfulSmoke.baseline")) throw new AssertionError("Baseline unexpectedly loaded");
                if (mode.equals("both")) {
                    boolean sized = Class.forName("com.simibubi.create.content.fluids.transfer.FillingRecipe")
                            .getMethod("getRequiredFluid").getReturnType().getName().endsWith("SizedFluidIngredient");
                    if (sized != Boolean.getBoolean("zinzincfix.compat.createSizedFluids"))
                        throw new AssertionError("Discovered Create API detection disagrees with loaded class");
                    for (String name : List.of("content.fluids.spout.SpoutBlockEntity", "content.kinetics.mixer.MechanicalMixerBlockEntity",
                            "content.kinetics.press.MechanicalPressBlockEntity", "content.kinetics.deployer.DeployerBlockEntity",
                            "content.kinetics.millstone.MillstoneBlockEntity", "content.kinetics.saw.SawBlockEntity",
                            "content.kinetics.crafter.MechanicalCrafterBlockEntity", "content.kinetics.crusher.CrushingWheelControllerBlockEntity")) {
                        Class.forName("com.simibubi.create." + name);
                    }
                    Class.forName("com.simibubi.create.content.fluids.spout.SpoutBlockEntity").getMethod("pjs$getRunningRecipe");
                } else if (Boolean.getBoolean("zinzincfix.compat.createSizedFluids")) {
                    throw new AssertionError("Fluid patch enabled without both mods");
                }
                if (Boolean.getBoolean("powerfulSmoke.stove") && (mode.equals("both") || mode.equals("powerful"))) {
                    var stove = Class.forName("vectorwing.farmersdelight.common.block.entity.StoveBlockEntity");
                    boolean inherited = stove.getSuperclass().getSimpleName().equals("AbstractStoveBlockEntity");
                    if (inherited != Boolean.getBoolean("zinzincfix.compat.abstractStove"))
                        throw new AssertionError("Stove API detection disagrees with loaded class");
                    stove.getMethod("pjs$getRunningRecipe");
                    stove.getMethod("pjs$getProgress");
                } else if (Boolean.getBoolean("zinzincfix.compat.abstractStove")) {
                    throw new AssertionError("Stove patch enabled without optional pair");
                }
                System.out.println("POWERFUL LOAD PASS: " + mode + "; original mods constructed and registered");
                if (!Boolean.getBoolean("powerfulSmoke.gameTests")) finish(0);
            } catch (Throwable failure) { failure.printStackTrace(); finish(1); }
        }));
    }

    public static void afterFrame() {
        if (!(Minecraft.getInstance().screen instanceof LoadingErrorScreen) || !ModLoader.hasErrors()) return;
        boolean oldFluidMissing = ModLoader.getLoadingErrors().stream().anyMatch(issue -> {
            for (Throwable cause = issue.cause(); cause != null; cause = cause.getCause()) {
                if (cause instanceof ClassNotFoundException && cause.getMessage().contains("create.foundation.fluid.FluidIngredient")) return true;
            }
            return false;
        });
        boolean oldStoveMissing = ModLoader.getLoadingErrors().stream().anyMatch(issue -> {
            for (Throwable cause = issue.cause(); cause != null; cause = cause.getCause()) {
                if (String.valueOf(cause.getMessage()).contains("@Shadow field INVENTORY_SLOT_COUNT")) return true;
            }
            return false;
        });
        if (Boolean.getBoolean("powerfulSmoke.baseline") && Boolean.getBoolean("powerfulSmoke.stove") && oldStoveMissing) {
            System.out.println("POWERFUL STOVE BASELINE PASS: original StoveMixin reproduced missing INVENTORY_SLOT_COUNT");
            finish(0);
        }
        if (Boolean.getBoolean("powerfulSmoke.baseline") && oldFluidMissing) {
            System.out.println("POWERFUL BASELINE PASS: original SpoutMixin reproduced missing Create FluidIngredient");
            finish(0);
        }
        System.err.println("POWERFUL FAIL: unexpected mod loading error " + ModLoader.getLoadingErrors());
        finish(1);
    }

    static void finish(int code) {
        System.out.flush(); System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }
}
