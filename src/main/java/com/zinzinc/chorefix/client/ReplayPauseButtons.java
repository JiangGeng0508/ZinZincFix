// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import com.zinzinc.chorefix.mixin.client.replaymod.ScreenWidgetAccessor;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/** Native screen widgets delegating all recording behavior to Replay's controls. */
public final class ReplayPauseButtons {
    private ReplayPauseButtons() {}

    public static List<WeakReference<RecordingButton>> attach(Object controls, Screen screen,
            Collection<AbstractWidget> widgets) {
        try {
            Api api = Api.INSTANCE;
            Object panel = api.panel.get(controls);
            // Minimal-mode warnings still need the jGui root, but the recording
            // panel must not be added to its independent render/input layer.
            api.setContainer.invoke(panel, api.wrap.invoke(null, screen));
            AbstractWidget exit = widgets.stream().filter(ReplayPauseButtons::isExit).findFirst().orElse(null);
            var pause = new RecordingButton(screen, exit, 0, api.pause.get(controls));
            var stop = new RecordingButton(screen, exit, 1, api.stop.get(controls));
            var accessor = (ScreenWidgetAccessor) screen;
            accessor.zinzincfix$addWidget(pause);
            accessor.zinzincfix$addWidget(stop);
            return List.of(new WeakReference<>(pause), new WeakReference<>(stop));
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not attach Replay recording controls to the pause menu", failure);
        }
    }

    public static void refresh(List<WeakReference<RecordingButton>> buttons) {
        if (buttons == null) return;
        for (var reference : buttons) {
            var button = reference.get();
            if (button != null) button.refresh();
        }
    }

    private static boolean isExit(AbstractWidget widget) {
        return widget.getMessage().getContents() instanceof TranslatableContents text
                && (text.getKey().equals("menu.returnToMenu") || text.getKey().equals("menu.disconnect"));
    }

    public static final class RecordingButton extends Button {
        private final Screen screen;
        private final AbstractWidget anchor;
        private final int column;
        private final Object delegate;

        private RecordingButton(Screen screen, AbstractWidget anchor, int column, Object delegate) {
            super(0, 0, 98, 20, Component.empty(), ignored -> click(delegate), DEFAULT_NARRATION);
            this.screen = screen;
            this.anchor = anchor;
            this.column = column;
            this.delegate = delegate;
            refresh();
        }

        private static void click(Object delegate) {
            try {
                ((Runnable) Api.INSTANCE.onClick.invoke(delegate)).run();
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException("Could not invoke Replay recording control", failure);
            }
        }

        private void refresh() {
            try {
                setMessage(Component.literal((String) Api.INSTANCE.label.invoke(delegate)));
                active = (boolean) Api.INSTANCE.enabled.invoke(delegate);
                geometry();
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException("Could not update Replay recording control", failure);
            }
        }

        private void geometry() {
            int totalWidth = anchor == null ? 200 : anchor.getWidth();
            int leftWidth = Math.max(1, (totalWidth - 4) / 2);
            width = column == 0 ? leftWidth : Math.max(1, totalWidth - 4 - leftWidth);
            setX((anchor == null ? screen.width / 2 - 100 : anchor.getX()) + (column == 0 ? 0 : leftWidth + 4));
            setY(anchor == null ? screen.height / 4 + 128 : anchor.getY() + anchor.getHeight() + 4);
        }

        // AbstractWidget.render() is final and performs hit testing before
        // renderWidget(). Resolve geometry here for both rendering and input.
        @Override public int getX() { geometry(); return super.getX(); }
        @Override public int getY() { geometry(); return super.getY(); }
        @Override public int getWidth() { geometry(); return super.getWidth(); }
    }

    private static final class Api {
        private static final Api INSTANCE = new Api();
        private final Field panel, pause, stop;
        private final Method setContainer, wrap, onClick, label, enabled;

        private Api() {
            try {
                var controls = Class.forName("com.replaymod.recording.gui.GuiRecordingControls");
                panel = field(controls, "panel");
                pause = field(controls, "buttonPauseResume");
                stop = field(controls, "buttonStartStop");
                var element = Class.forName("de.johni0702.minecraft.gui.element.AbstractGuiElement");
                var button = Class.forName("de.johni0702.minecraft.gui.element.GuiButton");
                setContainer = element.getMethod("setContainer", Class.forName("de.johni0702.minecraft.gui.container.GuiContainer"));
                wrap = Class.forName("de.johni0702.minecraft.gui.container.VanillaGuiScreen").getMethod("wrap", Screen.class);
                onClick = button.getMethod("getOnClick");
                label = button.getMethod("getLabel");
                enabled = button.getMethod("isEnabled");
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException("Unsupported Replay recording control API", failure);
            }
        }

        private static Field field(Class<?> type, String name) throws NoSuchFieldException {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        }
    }
}
