// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.xaerosmoke;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.map.gui.GuiMap;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;

public final class ClientChecks {
    public static void run(String mode) throws Exception {
        // Class loading applies all original Xaero / Plus mixins through the
        // real NeoForge pipeline, including ZinZincFix's packaged coremod.
        var methods = Arrays.asList(GuiMap.class.getDeclaredMethods());
        Method click = methods.stream().filter(it -> it.getName().contains("panMouseButtonClick")).findFirst().orElse(null);
        Method render = methods.stream().filter(it -> it.getName().contains("panMapOnRender")).findFirst().orElse(null);
        if (mode.equals("baseline")) {
            check(click != null && render != null, "Original auto-pan callbacks missing");
            var mc = Minecraft.getInstance();
            var map = new GuiMap(mc.screen, mc.screen, null, null);
            field("pan").setBoolean(map, true);
            field("panMouseStartX").setDouble(map, xaero.map.misc.Misc.getMouseX(mc, true) - 64);
            field("panMouseStartY").setDouble(map, xaero.map.misc.Misc.getMouseY(mc, true) - 32);
            Field x = field("cameraX"), z = field("cameraZ");
            double beforeX = x.getDouble(map), beforeZ = z.getDouble(map);
            render.setAccessible(true);
            render.invoke(map, new CallbackInfo("render", false), 0.5F);
            double firstX = x.getDouble(map), firstZ = z.getDouble(map);
            render.invoke(map, new CallbackInfo("render", false), 0.5F);
            check(firstX != beforeX && firstZ != beforeZ, "Baseline did not move camera");
            check(x.getDouble(map) != firstX && z.getDouble(map) != firstZ, "Baseline did not keep moving with stationary mouse");
            System.out.println("XAERO BASELINE PASS: original middle-button pan keeps moving with stationary mouse");
        } else {
            check(click == null && render == null, "Auto-pan callbacks still active");
            if (mode.equals("patched")) {
                check(methods.stream().anyMatch(it -> it.getName().contains("panMouseButtonRelease")), "Drawing Esc/Enter release handler was removed");
                check(methods.stream().anyMatch(it -> it.getName().contains("cancelClicksWhileDrawing")), "Drawing click handler was removed");
                check(methods.stream().anyMatch(it -> it.getName().contains("customInitGui")), "Other Plus UI additions were removed");
            }
            check(methods.stream().anyMatch(it -> it.getName().equals("mouseClicked")), "Native mouse press missing");
            check(methods.stream().anyMatch(it -> it.getName().equals("mouseReleased")), "Native mouse release missing");
            check(methods.stream().anyMatch(it -> it.getName().equals("render")), "Native map rendering missing");
            System.out.println("XAERO " + mode.toUpperCase() + " PASS: native input/render methods present; auto-pan absent"
                    + (mode.equals("patched") ? "; other Plus handlers retained" : "; XaeroPlus absent"));
        }
    }

    private static Field field(String name) throws Exception {
        var field = GuiMap.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
