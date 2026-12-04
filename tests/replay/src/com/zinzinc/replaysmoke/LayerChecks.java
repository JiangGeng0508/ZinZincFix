// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.replaysmoke;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import com.replaymod.core.ReplayMod;
import com.replaymod.replay.ReplayModReplay;
import com.replaymod.replay.gui.screen.GuiReplayViewer;
import com.replaymod.replaystudio.replay.ReplayMetaData;
import de.johni0702.minecraft.gui.container.GuiContainer;
import de.johni0702.minecraft.gui.container.GuiPanel;
import de.johni0702.minecraft.gui.element.GuiButton;
import de.johni0702.minecraft.gui.element.GuiElement;
import de.johni0702.minecraft.gui.element.GuiTextField;
import de.johni0702.minecraft.gui.popup.AbstractGuiPopup;
import de.johni0702.minecraft.gui.popup.GuiYesNoPopup;
import de.johni0702.minecraft.gui.utils.lwjgl.Point;
import de.johni0702.minecraft.gui.versions.callbacks.MouseCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class LayerChecks {
    private static final String[] CASES = {"rename", "delete", "edit", "nested"};
    private static GuiReplayViewer viewer;
    private static final List<GuiReplayViewer.GuiReplayEntry> entries = new ArrayList<>();
    private static int stage, frames, scenario, checks;
    private static AbstractGuiPopup<?> popup;
    private static NativeImage before;

    public static void afterFrame() throws Exception {
        var mc = Minecraft.getInstance();
        if (stage == 0) {
            if (!(mc.screen instanceof TitleScreen)) return;
            var root = ReplayMod.instance.folders.getReplayFolder();
            Files.createDirectories(root);
            for (int i = 0; i < 12; i++) {
                var meta = new ReplayMetaData();
                meta.setDate(1_796_342_400_000L - i * 60_000L);
                meta.setDuration(60_000);
                meta.setMcVersion("1.21.1");
                meta.setFileFormat("MCPR");
                meta.setFileFormatVersion(14);
                meta.setProtocolVersion(767);
                meta.setGenerator("Replay layer regression");
                meta.setServerName("Layer checks");
                try (var zip = new ZipOutputStream(Files.newOutputStream(root.resolve("2026_12_04_12_00_" + String.format("%02d", i) + ".mcpr")))) {
                    zip.putNextEntry(new ZipEntry("metaData.json"));
                    zip.write(new Gson().toJson(meta).getBytes(StandardCharsets.UTF_8));
                    zip.closeEntry();
                    zip.putNextEntry(new ZipEntry("recording.tmcpr"));
                    zip.closeEntry();
                }
            }
            viewer = new GuiReplayViewer(ReplayModReplay.instance);
            viewer.display();
            stage = 1; frames = 0;
            return;
        }
        if (++frames < 5) return;
        frames = 0;
        if (stage == 1) {
            entries.clear(); collect(viewer.list, GuiReplayViewer.GuiReplayEntry.class, entries);
            if (entries.size() != 12) return;
            check(entries.stream().allMatch(e -> e.name.getText().startsWith(ChatFormatting.UNDERLINE.toString())), "native timestamp names keep underline");
            before = shot("list-underlined");
            underline(false);
            stage = 2;
        } else if (stage == 2) {
            try (var after = shot("list-plain")) {
                int changed = 0;
                for (var entry : entries) {
                    Point p = position(entry.name);
                    if (p.getY() < 35 || p.getY() > mc.getWindow().getGuiScaledHeight() - 70) continue;
                    changed += differences(before, after, p.getX(), p.getY() + 8,
                            mc.font.width(entry.name.getText()), 2);
                }
                check(changed > 100, "normal replay list visibly renders underlines: " + changed);
            }
            before.close();
            underline(true);
            Point p = position(entries.getFirst());
            mouseDown(p.getX() + 10, p.getY() + 10);
            check(viewer.list.getSelected().size() == 1, "native list mouse selection");
            stage = 3;
        } else if (stage == 3) {
            if (scenario == 0 || scenario == 3) click(viewer.renameButton);
            else if (scenario == 1) click(viewer.deleteButton);
            else click((GuiButton) viewer.editorButton.getChildren().iterator().next());
            popup = currentPopup();
            check(popup != null, CASES[scenario] + " native popup opened");
            if (scenario == 3) {
                GuiYesNoPopup.open(popup, new de.johni0702.minecraft.gui.element.GuiLabel().setText("Nested modal layer"));
                popup = currentPopup();
                check(popup.getLayer() > 1, "nested popup gets a higher native layer");
            }
            List<GuiTextField> fields = new ArrayList<>(); collect(popup, GuiTextField.class, fields);
            fields.forEach(field -> field.setFocused(false));
            stage = 4;
        } else if (stage == 4) {
            before = shot(CASES[scenario] + "-underlined");
            underline(false);
            stage = 5;
        } else if (stage == 5) {
            try (var after = shot(CASES[scenario] + "-plain")) {
                var f = AbstractGuiPopup.class.getDeclaredField("popupContainer"); f.setAccessible(true);
                var panel = (GuiPanel) f.get(popup);
                Point p = position(panel);
                var size = panel.getMinSize();
                int changed = differences(before, after, p.getX() + 6, p.getY() + 6,
                        size.getWidth() - 12, size.getHeight() - 12);
                boolean patched = System.getProperty("replaySmoke.layers").equals("patched");
                check(patched ? changed == 0 : changed > 20,
                        CASES[scenario] + " popup underline leakage pixels=" + changed + ", patched=" + patched);
                System.out.println("REPLAY LAYERS PIXELS: " + CASES[scenario] + "=" + changed);
            }
            before.close(); underline(true);
            var close = AbstractGuiPopup.class.getDeclaredMethod("close"); close.setAccessible(true);
            while ((popup = currentPopup()) != null) close.invoke(popup);
            if (++scenario == CASES.length) {
                try (var files = Files.list(ReplayMod.instance.folders.getReplayFolder())) {
                    check(files.filter(p -> p.toString().endsWith(".mcpr")).count() == 12,
                            "cancelled dialogs preserve all recordings");
                }
                System.out.println("REPLAY LAYERS PASS: " + checks + " checks; mode=" + System.getProperty("replaySmoke.layers"));
                ReplaySmoke.finish(0);
            }
            viewer = new GuiReplayViewer(ReplayModReplay.instance); viewer.display();
            stage = 6;
        } else if (stage == 6) {
            entries.clear(); collect(viewer.list, GuiReplayViewer.GuiReplayEntry.class, entries);
            if (entries.size() != 12) return;
            Point p = position(entries.getFirst());
            mouseDown(p.getX() + 10, p.getY() + 10);
            check(viewer.list.getSelected().size() == 1, "native selection after dialog cancellation");
            stage = 3;
        }
    }

    private static AbstractGuiPopup<?> currentPopup() {
        return viewer.getChildren().stream().filter(AbstractGuiPopup.class::isInstance)
                .map(e -> (AbstractGuiPopup<?>) e).max(java.util.Comparator.comparingInt(AbstractGuiPopup::getLayer)).orElse(null);
    }

    private static void click(GuiButton button) {
        check(button.isEnabled(), "native action button enabled");
        Point p = position(button);
        check(mouseDown(p.getX() + 4, p.getY() + 4), "native action button accepts mouse click");
    }

    private static boolean mouseDown(int x, int y) {
        // Overlay callbacks run first; an ordinary jGui screen receives the
        // remaining click through Minecraft's Screen mouse handler.
        return MouseCallback.EVENT.invoker().mouseDown(x, y, 0)
                || Minecraft.getInstance().screen.mouseClicked(x, y, 0);
    }

    private static Point position(GuiElement<?> element) {
        // jGui rejects coordinates outside scrollable viewports. Start inside
        // the list, then subtract the converted point to recover its origin.
        var window = Minecraft.getInstance().getWindow();
        int x = window.getGuiScaledWidth() / 2, y = window.getGuiScaledHeight() / 3;
        Point p = new Point(x, y); element.getContainer().convertFor(element, p);
        return new Point(x - p.getX(), y - p.getY());
    }

    private static <T> void collect(GuiElement<?> root, Class<T> type, List<T> result) {
        if (type.isInstance(root)) result.add(type.cast(root));
        if (root instanceof GuiContainer<?> container)
            for (var child : container.getChildren()) collect(child, type, result);
    }

    private static void underline(boolean enabled) {
        entries.forEach(e -> e.name.setText((enabled ? ChatFormatting.UNDERLINE.toString() : "")
                + ChatFormatting.stripFormatting(e.name.getText())));
    }

    private static NativeImage shot(String name) throws Exception {
        var mc = Minecraft.getInstance();
        var image = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        image.writeToFile(mc.gameDirectory.toPath().resolve(name + ".png").toFile());
        return image;
    }

    private static int differences(NativeImage a, NativeImage b, int x, int y, int width, int height) {
        double scale = Minecraft.getInstance().getWindow().getGuiScale();
        int changed = 0;
        for (int py = Math.max(0, (int)(y * scale)); py < Math.min(a.getHeight(), (int)((y + height) * scale)); py++)
            for (int px = Math.max(0, (int)(x * scale)); px < Math.min(a.getWidth(), (int)((x + width) * scale)); px++)
                if (a.getPixelRGBA(px, py) != b.getPixelRGBA(px, py)) changed++;
        return changed;
    }

    private static void check(boolean result, String message) {
        checks++;
        if (!result) throw new AssertionError(message);
    }
}
