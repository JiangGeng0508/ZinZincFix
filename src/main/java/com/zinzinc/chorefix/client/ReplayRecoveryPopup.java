// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.zip.ZipFile;
import net.minecraft.CrashReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class ReplayRecoveryPopup {
    private static final String GUI = "de.johni0702.minecraft.gui.";
    private static final Set<Object> RECOVERY_CONTAINERS = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Logger LOGGER = LogManager.getLogger(ReplayRecoveryPopup.class);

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

            // Use GuiSavingReplay itself: the native title, filename/X row,
            // Done button dimensions, spacing and background remain the same.
            Object saving = newSaving(core);
            Object panel = field(saving, "panel");
            Class<?> element = Class.forName(GUI + "element.GuiElement");
            call(panel, "removeElement", new Class<?>[]{element}, field(saving, "progressBar"));
            call(field(saving, "label"), "setText", new Class<?>[]{String.class}, I18n.get("zinzincfix.replay.recovery.title"));
            Object metadata = metadata(replay);
            Class<?> metadataType = Class.forName("com.replaymod.replaystudio.replay.ReplayMetaData");
            Object name = privateCall(saving, "addOutput", new Class<?>[]{Path.class, metadataType}, replay, metadata);
            Class<?> focusable = Class.forName(GUI + "function.Focusable");
            Object focusables = Array.newInstance(focusable, 1); Array.set(focusables, 0, name);
            Class.forName(GUI + "utils.Utils").getMethod("link", focusables.getClass()).invoke(null, focusables);
            call(name, "setI18nHint", new Class<?>[]{String.class, Object[].class},
                    "zinzincfix.replay.recovery.discard", new Object[0]);
            Object row = call(name, "getContainer", new Class<?>[0]);
            for (Object child : (Iterable<?>) call(row, "getChildren", new Class<?>[0])) {
                if (child == name) continue;
                Object tooltip = Class.forName(GUI + "element.GuiTooltip").getConstructor().newInstance();
                call(tooltip, "setI18nText", new Class<?>[]{String.class, Object[].class},
                        "zinzincfix.replay.recovery.discard", new Object[0]);
                call(child, "setTooltip", new Class<?>[]{element}, tooltip);
            }
            // Replace only the native apply action: a kept name recovers; an
            // empty name discards the incomplete cache via Replay's convention.
            @SuppressWarnings("unchecked")
            List<Runnable> actions = (List<Runnable>) field(saving, "apply");
            actions.clear();
            actions.add(() -> {
                try {
                    String selectedName = (String) call(name, "getText", new Class<?>[0]);
                    if (selectedName.isEmpty()) ReplayRecordingState.dismiss(replay);
                    else recover(dialog, core, replay, selectedName);
                } catch (IOException | ReflectiveOperationException failure) {
                    error(core, failure, "Recovering replay file");
                }
            });
            Object done = Class.forName(GUI + "element.GuiButton").getConstructor().newInstance();
            call(done, "setSize", new Class<?>[]{int.class, int.class}, 150, 20);
            call(done, "setI18nLabel", new Class<?>[]{String.class, Object[].class}, "replaymod.gui.done", new Object[0]);
            call(done, "onClick", new Class<?>[]{Runnable.class}, (Runnable) () -> {
                try { privateCall(saving, "apply", new Class<?>[0]); }
                catch (ReflectiveOperationException failure) { error(core, failure, "Applying replay recovery choice"); }
            });
            Class<?> layoutData = Class.forName(GUI + "layout.LayoutData");
            Object alignment = Class.forName(GUI + "layout.VerticalLayout$Data").getConstructor(double.class).newInstance(0.5);
            Object elements = Array.newInstance(element, 1); Array.set(elements, 0, done);
            call(panel, "addElements", new Class<?>[]{layoutData, elements.getClass()}, alignment, elements);
            open(saving);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("ZinZincFix could not create Replay's recovery panel", unwrap(failure));
        }
    }

    private static void recover(Object dialog, Object core, Path replay, String name) throws ReflectiveOperationException {
        Object progress = newSaving(core);
        call(field(progress, "label"), "setText", new Class<?>[]{String.class}, I18n.get("zinzincfix.replay.recovery.recovering"));
        Object bar = call(progress, "getProgressBar", new Class<?>[0]);
        Thread worker = new Thread(() -> {
            later(core, () -> openUnchecked(progress));
            try {
                ((ReplayRecoveryActions) dialog).zinzincfix$tryRecover(value -> {
                    try { call(bar, "setProgress", new Class<?>[]{float.class}, value); }
                    catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
                });
                later(core, () -> {
                    try {
                        // Use the normal save dialog's filename validation,
                        // destination folder and collision handling after recovery.
                        privateCall(progress, "applyOutput", new Class<?>[]{Path.class, String.class}, replay, name);
                        call(progress, "close", new Class<?>[0]);
                    } catch (ReflectiveOperationException failure) {
                        closeUnchecked(progress); error(core, failure, "Naming recovered replay");
                    }
                });
            } catch (Exception failure) {
                later(core, () -> { closeUnchecked(progress); error(core, failure, "Recovering replay file"); });
            }
        }, "zinzincfix-replay-recovery");
        worker.start();
    }

    private static Object metadata(Path replay) throws ReflectiveOperationException {
        Class<?> type = Class.forName("com.replaymod.replaystudio.replay.ReplayMetaData");
        try {
            // Opening/closing a ReplayFile can consume its temporary changes.
            // Preview only the JSON or the existing ZIP entry, leaving the cache alone.
            Path draft = ReplayRecordingState.temporaryDirectory(replay).resolve("changed/metaData.json");
            String json = null;
            if (Files.isRegularFile(draft)) json = Files.readString(draft, StandardCharsets.UTF_8);
            else if (Files.isRegularFile(replay)) {
                try (ZipFile zip = new ZipFile(replay.toFile())) {
                    var entry = zip.getEntry("metaData.json");
                    if (entry != null) {
                        try (var input = zip.getInputStream(entry)) {
                            json = new String(input.readAllBytes(), StandardCharsets.UTF_8);
                        }
                    }
                }
            }
            if (json != null) {
                Object metadata = new Gson().fromJson(json, type);
                if (metadata != null) return metadata;
            }
        } catch (IOException | RuntimeException failure) {
            LogUtils.getLogger().warn("Could not read recovery preview metadata; keeping the recovery choice", failure);
        }
        Object fallback = type.getConstructor().newInstance();
        call(fallback, "setDate", new Class<?>[]{long.class}, System.currentTimeMillis());
        call(fallback, "setMcVersion", new Class<?>[]{String.class}, "1.21.1");
        return fallback;
    }

    public static GuiGraphics beginDraw(Object container, Object renderer) {
        if (!RECOVERY_CONTAINERS.contains(container)) return null;
        try {
            GuiGraphics graphics = (GuiGraphics) call(renderer, "getContext", new Class<?>[0]);
            graphics.pose().pushPose(); graphics.pose().translate(0, 0, 300);
            return graphics;
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("ZinZincFix could not draw Replay's recovery panel", unwrap(failure));
        }
    }

    private static Object newSaving(Object core) throws ReflectiveOperationException {
        return Class.forName("com.replaymod.recording.gui.GuiSavingReplay")
                .getConstructor(Class.forName("com.replaymod.core.ReplayMod")).newInstance(core);
    }

    private static void open(Object saving) throws ReflectiveOperationException {
        call(saving, "open", new Class<?>[0]);
        RECOVERY_CONTAINERS.add(call(field(saving, "panel"), "getContainer", new Class<?>[0]));
    }

    private static void openUnchecked(Object saving) {
        try { open(saving); }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException(unwrap(failure)); }
    }

    private static void closeUnchecked(Object saving) {
        try { call(saving, "close", new Class<?>[0]); }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException(unwrap(failure)); }
    }

    private static void later(Object core, Runnable action) {
        try { call(core, "runLater", new Class<?>[]{Runnable.class}, action); }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException(unwrap(failure)); }
    }

    private static void error(Object core, Throwable failure, String context) {
        later(core, () -> {
            try {
                Class<?> container = Class.forName(GUI + "container.GuiContainer");
                Object screen = Class.forName(GUI + "container.VanillaGuiScreen")
                        .getMethod("wrap", Screen.class).invoke(null, Minecraft.getInstance().screen);
                Class.forName("com.replaymod.core.utils.Utils")
                        .getMethod("error", Logger.class, container, CrashReport.class, Runnable.class)
                        .invoke(null, LOGGER, screen, CrashReport.forThrowable(failure, context), (Runnable) () -> {});
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Could not show Replay's error panel", unwrap(error));
            }
        });
    }

    private static Object field(Object object, String name) throws ReflectiveOperationException {
        for (Class<?> type = object.getClass(); type != null; type = type.getSuperclass()) {
            try { Field field = type.getDeclaredField(name); field.setAccessible(true); return field.get(object); }
            catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(name);
    }

    private static Object call(Object object, String name, Class<?>[] types, Object... arguments) throws ReflectiveOperationException {
        return object.getClass().getMethod(name, types).invoke(object, arguments);
    }

    private static Object privateCall(Object object, String name, Class<?>[] types, Object... arguments) throws ReflectiveOperationException {
        Method method = object.getClass().getDeclaredMethod(name, types); method.setAccessible(true);
        return method.invoke(object, arguments);
    }

    private static Throwable unwrap(ReflectiveOperationException failure) {
        return failure instanceof InvocationTargetException invocation ? invocation.getCause() : failure;
    }
}
