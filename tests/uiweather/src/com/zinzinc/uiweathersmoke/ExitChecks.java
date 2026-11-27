// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.uiweathersmoke;

import com.minenash.seamless_loading_screen.DisplayMode;
import com.minenash.seamless_loading_screen.OnLeaveHelper;
import com.minenash.seamless_loading_screen.ScreenshotLoader;
import com.minenash.seamless_loading_screen.config.SeamlessLoadingScreenConfig;
import com.mojang.blaze3d.systems.TimerQuery;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import static com.zinzinc.uiweathersmoke.Entrypoint.check;

public final class ExitChecks {
    private static int frames, callbacks;
    private static Path screenshot;
    private static int oldWidth, oldHeight;
    private static com.mojang.blaze3d.pipeline.RenderTarget oldTarget;

    public static void begin() throws Exception {
        var mc = Minecraft.getInstance();
        if (Boolean.getBoolean("panoramaSmoke.failureProbe")) PanoramaFailures.run();
        check(TimerQuery.getInstance().isPresent(), "real GPU timer queries are supported");
        oldWidth = mc.getWindow().getWidth(); oldHeight = mc.getWindow().getHeight();
        oldTarget = mc.getMainRenderTarget();
        SeamlessLoadingScreenConfig.get().resolution = SeamlessLoadingScreenConfig.ScreenshotResolution.Normal;
        SeamlessLoadingScreenConfig.get().updateWorldIcon = true;
        ScreenshotLoader.displayMode = DisplayMode.ENABLED;
        // The test creates a world directly instead of clicking its selection
        // entry, so supply the same native screenshot name initialization.
        ScreenshotLoader.setScreenshot("compat-test");
        screenshot = Path.of(ScreenshotLoader.getFileName());
        var screen = new PauseScreen(true); mc.setScreen(screen);
        var exit = screen.children().stream().filter(it -> it instanceof Button button && button.getMessage().getContents() instanceof TranslatableContents text
                && text.getKey().equals("menu.returnToMenu")).map(it -> (Button) it).findFirst().orElseThrow();
        exit.onPress();
        check(OnLeaveHelper.attemptScreenShot && mc.level != null, "native exit button starts Seamless screenshot task");
        Runnable nativeAction = OnLeaveHelper.onceFinished;
        OnLeaveHelper.onceFinished = () -> { callbacks++; nativeAction.run(); };
        // Seamless hides F3 when starting a capture; restore it before the
        // capture frame so the test reproduces the report's active GPU query.
        if (!mc.getDebugOverlay().showDebugScreen()) mc.getDebugOverlay().toggleOverlay();
    }

    public static void frame() throws Exception {
        var mc = Minecraft.getInstance();
        if (++frames > 1200) throw new AssertionError("Exit did not finish");
        if (mc.level != null || !(mc.screen instanceof TitleScreen)) return;
        for (int i = 0; i < 6; i++) {
            if (!Files.isRegularFile(mc.gameDirectory.toPath().resolve("config/last-world-panorama/screenshots/panorama_" + i + ".png")))
                return; // Panorama saves on the IO pool.
        }
        check(callbacks == 1, "disconnect callback executes exactly once");
        check(!OnLeaveHelper.attemptScreenShot, "Seamless capture state is cleared");
        check(mc.getWindow().getWidth() == oldWidth && mc.getWindow().getHeight() == oldHeight, "capture restores framebuffer dimensions");
        check(mc.getMainRenderTarget() == oldTarget, "capture restores original main target");
        check(org.lwjgl.opengl.GL30.glIsFramebuffer(oldTarget.frameBufferId), "original framebuffer remains valid after capture");
        check(Files.isRegularFile(screenshot), "Seamless saved the world screenshot");
        try (var stream = Files.newInputStream(screenshot); var image = NativeImage.read(stream)) {
            check(image.getWidth() > 0 && image.getHeight() > 0, "Seamless screenshot is readable");
        }
        for (int i = 0; i < 6; i++) {
            Path face = mc.gameDirectory.toPath().resolve("config/last-world-panorama/screenshots/panorama_" + i + ".png");
            try (var stream = Files.newInputStream(face); var image = NativeImage.read(stream)) {
                check(image.getWidth() == 1024 && image.getHeight() == 1024, "Panorama face " + i + " saved intact");
                var colors = new java.util.HashSet<Integer>();
                for (int y = 0; y < image.getHeight(); y += 8) for (int x = 0; x < image.getWidth(); x += 8)
                    colors.add(image.getPixelRGBA(x, y));
                System.out.println("PANORAMA CONTENT: face=" + i + " colors=" + colors.size());
                if (i < 4) check(Boolean.getBoolean("panoramaSmoke.missingExpected") ? colors.size() == 1 : colors.size() > 10,
                        Boolean.getBoolean("panoramaSmoke.missingExpected") ? "old Iris capture reproduces a solid fog color" : "horizontal capture contains world geometry");
            }
        }
        Entrypoint.pass();
    }
}
