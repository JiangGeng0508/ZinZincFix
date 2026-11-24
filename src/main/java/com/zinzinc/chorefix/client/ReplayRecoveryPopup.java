// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Style;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public final class ReplayRecoveryPopup {
    private static final String GUI = "de.johni0702.minecraft.gui.";
    private static final Set<Object> RECOVERY_CONTAINERS = Collections.newSetFromMap(new WeakHashMap<>());

    private ReplayRecoveryPopup() {}

    public static void show(Object dialog, Object core) {
        try {
            Path replay = ((File) field(dialog, "file")).toPath();
            if (ReplayRecordingState.neverStarted(replay)) {
                try {
                    ReplayRecordingState.dismiss(replay);
                    LogUtils.getLogger().info("ZinZincFix: skipped recovery of recording that never started: {}", replay);
                    return;
                } catch (IOException e) {
                    LogUtils.getLogger().warn("ZinZincFix: could not dismiss unstarted recording {}; keeping recovery", replay, e);
                }
            }

            // ReforgedPlay's optional jGui differs from Replay's published,
            // shaded API. Resolve it only when its guarded mixin actually runs.
            Class<?> element = Class.forName(GUI + "element.GuiElement");
            Object panel = field(dialog, "contentPanel");
            call(dialog, "removeElement", new Class<?>[]{element}, panel);
            call(call(panel, "getLayout", new Class<?>[0]), "setSpacing", new Class<?>[]{int.class}, 6);
            Object processes = call(core, "getBackgroundProcesses", new Class<?>[0]);
            Object yes = field(dialog, "yesButton"), no = field(dialog, "noButton");
            Object black = Class.forName(GUI + "utils.Colors").getField("BLACK").get(null);
            Class<?> color = Class.forName(GUI + "utils.lwjgl.ReadableColor");
            Object textPanel = field(dialog, "textPanel");
            int textWidth = Math.min(230, Minecraft.getInstance().getWindow().getGuiScaledWidth() - 30);
            Class<?> layoutData = Class.forName(GUI + "layout.LayoutData");
            Object alignment = Class.forName(GUI + "layout.VerticalLayout$Data")
                    .getConstructor(double.class).newInstance(0.5);
            for (Object label : new ArrayList<>((Collection<?>) call(textPanel, "getChildren", new Class<?>[0]))) {
                String text = (String) call(label, "getText", new Class<?>[0]);
                call(textPanel, "removeElement", new Class<?>[]{element}, label);
                for (var line : Minecraft.getInstance().font.getSplitter().splitLines(text, textWidth, Style.EMPTY)) {
                    Object wrapped = Class.forName(GUI + "element.GuiLabel").getConstructor().newInstance();
                    call(wrapped, "setText", new Class<?>[]{String.class}, line.getString());
                    call(wrapped, "setColor", new Class<?>[]{color}, black);
                    Object elements = Array.newInstance(element, 1);
                    Array.set(elements, 0, wrapped);
                    call(textPanel, "addElements", new Class<?>[]{layoutData, elements.getClass()}, alignment, elements);
                }
            }
            int buttonWidth = Math.min(100, (textWidth - 5) / 2);
            call(yes, "setSize", new Class<?>[]{int.class, int.class}, buttonWidth, 20);
            call(no, "setSize", new Class<?>[]{int.class, int.class}, buttonWidth, 20);
            call(yes, "onClick", new Class<?>[]{Runnable.class}, (Runnable) () -> {
                remove(processes, panel, element);
                ((ReplayRecoveryActions) dialog).zinzincfix$recoverInBackground();
            });
            call(no, "onClick", new Class<?>[]{Runnable.class}, (Runnable) () -> {
                try {
                    ReplayRecordingState.dismiss(replay);
                    remove(processes, panel, element);
                } catch (IOException e) {
                    LogUtils.getLogger().error("ZinZincFix: could not dismiss Replay recovery for {}", replay, e);
                }
            });
            call(processes, "addProcess", new Class<?>[]{element}, panel);
            RECOVERY_CONTAINERS.add(call(panel, "getContainer", new Class<?>[0]));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("ZinZincFix could not create Replay's recovery panel", unwrap(e));
        }
    }

    public static GuiGraphics beginDraw(Object container, Object renderer) {
        if (!RECOVERY_CONTAINERS.contains(container)) return null;
        try {
            GuiGraphics graphics = (GuiGraphics) call(renderer, "getContext", new Class<?>[0]);
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 300);
            return graphics;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("ZinZincFix could not draw Replay's recovery panel", unwrap(e));
        }
    }

    private static void remove(Object processes, Object panel, Class<?> element) {
        try {
            call(processes, "removeProcess", new Class<?>[]{element}, panel);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("ZinZincFix could not close Replay's recovery panel", unwrap(e));
        }
    }

    private static Object field(Object object, String name) throws ReflectiveOperationException {
        return object.getClass().getField(name).get(object);
    }

    private static Object call(Object object, String name, Class<?>[] types, Object... arguments)
            throws ReflectiveOperationException {
        return object.getClass().getMethod(name, types).invoke(object, arguments);
    }

    private static Throwable unwrap(ReflectiveOperationException e) {
        return e instanceof InvocationTargetException invocation ? invocation.getCause() : e;
    }
}
