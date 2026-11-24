// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.uiweathersmoke;

import com.replaymod.core.ReplayMod;
import com.replaymod.recording.ReplayModRecording;
import com.replaymod.recording.Setting;
import com.replaymod.recording.gui.GuiRecordingControls;
import de.johni0702.minecraft.gui.container.VanillaGuiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.tastytrash.spatialGUI.api.SpatialGUIAPI;
import org.tastytrash.spatialGUI.config.ConfigManager;
import org.tastytrash.spatialGUI.render.SpatialGUIRenderer;
import java.util.List;
import static com.zinzinc.uiweathersmoke.Entrypoint.check;

public final class UiChecks {
    private static PauseScreen screen;
    private static int frames, inside, outside;
    private static GuiRecordingControls controls;

    public static void configure() {
        var settings = ReplayMod.instance.getSettingsRegistry();
        settings.set(Setting.RECORD_SINGLEPLAYER, true);
        settings.set(Setting.AUTO_START_RECORDING, true);
        settings.set(Setting.AUTO_POST_PROCESS, false);
        settings.set(Setting.RENAME_DIALOG, false);
        ConfigManager.config().pauseScreen = true;
        ConfigManager.config().renderScalePercent = 65;
    }

    public static void begin() throws Exception {
        var handler = ReplayModRecording.instance.getConnectionEventHandler();
        check(handler.getPacketListener() != null, "actual integrated world is recorded");
        var field = handler.getClass().getDeclaredField("guiControls"); field.setAccessible(true);
        controls = (GuiRecordingControls) field.get(handler);
        screen = new PauseScreen(true);
        Minecraft.getInstance().setScreen(screen);
    }

    public static void rendered(Object widget) {
        if (!widget.getClass().getName().contains("ReplayPauseButtons$RecordingButton")) return;
        if (SpatialGUIRenderer.isExtractingScreen) inside++; else outside++;
    }

    private static List<Button> buttons() {
        return screen.children().stream().filter(it -> it.getClass().getName().contains("ReplayPauseButtons$RecordingButton"))
                .map(it -> (Button) it).toList();
    }

    public static void frame() throws Exception {
        if (++frames < 60) return;
        var mc = Minecraft.getInstance();
        check(SpatialGUIAPI.getCurrentScreen() == screen, "Spatial GUI captures the real pause menu");
        var buttons = buttons();
        if (Entrypoint.BASELINE) {
            check(buttons.isEmpty(), "baseline recording controls are absent from native menu");
            try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { shot.writeToFile(mc.gameDirectory.toPath().resolve("baseline-menu.png").toFile()); }
            Entrypoint.pass(); return;
        }
        check(buttons.size() == 2, "exactly two recording widgets in native menu");
        check(inside > 0 && outside == 0, "both recording buttons render inside the Spatial GUI surface");
        var root = VanillaGuiScreen.wrap(screen);
        var panelField = controls.getClass().getDeclaredField("panel"); panelField.setAccessible(true);
        var panel = (de.johni0702.minecraft.gui.container.GuiPanel) panelField.get(controls);
        check(panel.getContainer() == root && !root.getElements().containsKey(panel), "warning popup retains root without floating recording panel");
        var pause = buttons.get(0); var stop = buttons.get(1);
        check(!controls.isPaused() && !controls.isStopped() && pause.active, "native auto recording state");
        check(screen.mouseClicked(pause.getX() + 4, pause.getY() + 4, 0), "menu dispatch reaches pause button");
        screen.mouseReleased(pause.getX() + 4, pause.getY() + 4, 0);
        check(controls.isPaused() && pause.getMessage().getString().contains("Resume"), "native pause callback and label update");
        pause.onPress(); check(!controls.isPaused(), "native resume callback");
        stop.onPress(); check(controls.isStopped() && !pause.active, "stop disables pause immediately");
        check(!screen.mouseClicked(pause.getX() + 4, pause.getY() + 4, 0), "disabled recording button rejects mouse click");
        stop.onPress(); check(!controls.isStopped() && !controls.isPaused() && pause.active, "start restores recording and enabled state");
        var exit = screen.children().stream().filter(it -> it instanceof Button button && button.getMessage().getContents() instanceof TranslatableContents text
                && text.getKey().equals("menu.returnToMenu")).map(it -> (Button) it).findFirst().orElseThrow();
        exit.setX(exit.getX() + 13); exit.setY(exit.getY() - 7); exit.setWidth(220);
        check(pause.getX() == exit.getX() && pause.getY() == exit.getY() + exit.getHeight() + 4
                && stop.getX() == pause.getX() + pause.getWidth() + 4 && pause.getWidth() + stop.getWidth() + 4 == exit.getWidth(), "recording row follows anchor movement and width before rendering");
        screen.resize(mc, screen.width + 20, screen.height + 10);
        check(buttons().size() == 2, "screen reinitialization does not duplicate buttons");
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { shot.writeToFile(mc.gameDirectory.toPath().resolve("spatial-menu.png").toFile()); }
        var minimal = ReplayMod.class.getDeclaredField("minimalMode"); minimal.setAccessible(true);
        minimal.setBoolean(ReplayMod.instance, true);
        var currentRoot = VanillaGuiScreen.wrap(screen);
        int before = currentRoot.getElements().size();
        try {
            buttons().get(0).onPress();
            check(currentRoot.getElements().size() == before + 1, "minimal-mode button opens native warning popup");
            check(!controls.isPaused() && !controls.isStopped(), "minimal-mode warning preserves recording state");
        } finally { minimal.setBoolean(ReplayMod.instance, false); }
        Entrypoint.pass();
    }
}
