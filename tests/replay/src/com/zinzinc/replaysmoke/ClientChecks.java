// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.replaysmoke;

import com.replaymod.core.ReplayMod;
import com.replaymod.recording.gui.GuiRecordingControls;
import com.replaymod.recording.gui.GuiSavingReplay;
import com.replaymod.recording.packet.PacketListener;
import com.replaymod.replaystudio.replay.ReplayMetaData;
import com.zinzinc.chorefix.client.ReplayRecordingState;
import de.johni0702.minecraft.gui.container.GuiPanel;
import de.johni0702.minecraft.gui.element.GuiButton;
import de.johni0702.minecraft.gui.element.GuiLabel;
import de.johni0702.minecraft.gui.element.GuiTextField;
import de.johni0702.minecraft.gui.utils.lwjgl.Point;
import de.johni0702.minecraft.gui.versions.callbacks.MouseCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.tuple.Pair;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

public final class ClientChecks {
    private static int stage, renderedFrames, checks;
    private static GuiPanel processes, remaining;
    private static Path root;

    public static void afterFrame() throws Exception {
        var mc = Minecraft.getInstance();
        var core = ReplayMod.instance;
        if (stage == 0) {
            root = core.folders.getReplayFolder();
            var field = core.getBackgroundProcesses().getClass().getDeclaredField("panel");
            field.setAccessible(true);
            processes = (GuiPanel) field.get(core.getBackgroundProcesses());
            check(processes.getChildren().isEmpty(), "Clean startup unexpectedly has recovery panels");
            if (Boolean.getBoolean("replaySmoke.restart")) {
                check(Files.isDirectory(root.resolve("seed-source.mcpr.del")), "Fresh startup did not dismiss unstarted cache");
                check(!Files.exists(root.resolve("seed-source.mcpr.tmp")), "Fresh startup retained recovery candidate");
                System.out.println("REPLAY RESTART PASS: actual startup scan after forced termination; no recovery popup");
                ReplaySmoke.finish(0);
            }
            if (Boolean.getBoolean("replaySmoke.seed")) seed("forced-waiting", false, false, false);
            seed("waiting", false, false, false);
            seed("legacy", false, false, false);
            Files.delete(core.folders.getRecordingFolder().resolve("legacy.mcpr.tmp/zinzincfix.waiting"));
            seed("immediate-start", false, true, true);
            seed("paused", false, true, false);
            seed("auto", true, false, false);
            seed("corrupt", false, false, false);
            Files.writeString(core.folders.getRecordingFolder().resolve("corrupt.mcpr.tmp/changed/markers.json"), "[broken");
            seed("waiting-no-markers", false, false, false);
            Files.delete(core.folders.getRecordingFolder().resolve("waiting-no-markers.mcpr.tmp/changed/markers.json"));
            core.files.initialScan(core);
            check(mc.screen instanceof TitleScreen, "Recovery replaced menu");
            check(processes.getChildren().size() == 4, "Wrong recovery count: " + processes.getChildren().size());
            for (String name : new String[]{"waiting", "legacy", "waiting-no-markers"}) {
                check(Files.isDirectory(root.resolve(name + ".mcpr.del")), "Unstarted cache not dismissed: " + name);
                check(!Files.exists(root.resolve(name + ".mcpr.tmp")), "Unstarted cache still prompts: " + name);
            }
            // Navigate while the prompts are pending. Their actions must leave
            // the current menu intact, not reopen the parent captured at startup.
            var nextMenu = new TitleScreen();
            mc.setScreen(nextMenu);
            for (var wrapper : new ArrayList<>(processes.getChildren())) {
                var inner = wrapper.getClass().getDeclaredField("inner");
                inner.setAccessible(true);
                GuiPanel content = (GuiPanel) inner.get(wrapper);
                check(content.getChildren().size() == 3, "Recovery does not match native saving rows");
                check(content.getChildren().iterator().next() instanceof GuiLabel, "Missing native saving title");
                GuiPanel row = (GuiPanel) content.getChildren().stream().skip(1).findFirst().orElseThrow();
                var rowChildren = new ArrayList<>(row.getChildren());
                GuiTextField name = (GuiTextField) rowChildren.getFirst();
                GuiButton clear = (GuiButton) rowChildren.getLast();
                GuiButton done = (GuiButton) new ArrayList<>(content.getChildren()).getLast();
                check(name.getMinSize().getWidth() == 130 && clear.getMinSize().getWidth() == 20 && done.getMinSize().getWidth() == 150,
                        "Recovery dimensions differ from native filename/X/Done");
                if (name.getText().contains("immediate-start")) {
                    remaining = content;
                } else if (name.getText().contains("auto")) {
                    name.setText("recovered-auto");
                    done.getOnClick().run();
                } else {
                    clear.getOnClick().run();
                    check(name.getText().isEmpty(), "Native X does not clear recovery filename");
                    done.getOnClick().run();
                }
                check(mc.screen == nextMenu, "Recovery action navigated to captured menu");
            }
            check(remaining != null, "Manual Start lost recovery");
            stage = 1;
        } else if (stage == 1) {
            if (!Files.exists(root.resolve("recovered-auto.mcpr")) || processes.getChildren().size() != 1) return;
            if (++renderedFrames < 4) return;
            Point position = new Point(0, 0);
            remaining.getContainer().convertFor(remaining, position);
            int x = -position.getX(), y = -position.getY();
            var size = remaining.getMinSize();
            check(x > 0 && y >= 5, "Panel not in upper right: " + x + "," + y);
            check(x + size.getWidth() <= mc.getWindow().getGuiScaledWidth() - 5, "Panel extends beyond right edge");
            GuiSavingReplay reference = new GuiSavingReplay(core);
            reference.presentRenameDialog(List.of(Pair.of(root.resolve("reference.mcpr"), new ReplayMetaData())));
            var referenceField = GuiSavingReplay.class.getDeclaredField("panel"); referenceField.setAccessible(true);
            var referenceSize = ((GuiPanel) referenceField.get(reference)).getMinSize();
            GuiPanel referencePanel = (GuiPanel) referenceField.get(reference);
            GuiPanel referenceRow = (GuiPanel) new ArrayList<>(referencePanel.getChildren()).get(1);
            ((GuiTextField) new ArrayList<>(referenceRow.getChildren()).getFirst()).setFocused(false);
            check(size.getWidth() == referenceSize.getWidth() && size.getHeight() == referenceSize.getHeight(),
                    "Recovery is not the same panel size as normal saving");
            check(size.getHeight() < mc.getWindow().getGuiScaledHeight() / 2, "Panel fills screen vertically");
            try (var recovered = new java.util.zip.ZipFile(root.resolve("recovered-auto.mcpr").toFile())) {
                check(recovered.stream().noneMatch(entry -> entry.getName().startsWith("zinzincfix.")), "Internal state leaked into recording archive");
            }
            try (var screenshot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                screenshot.writeToFile(mc.gameDirectory.toPath().resolve("outcome.png").toFile());
            }
            // Dispatch through the same jGui mouse callback used by Replay's
            // MouseHandler mixin; Screen.mouseClicked alone bypasses that hook.
            GuiPanel row = (GuiPanel) remaining.getChildren().stream().skip(1).findFirst().orElseThrow();
            var clear = (GuiButton) new ArrayList<>(row.getChildren()).getLast();
            var done = (GuiButton) new ArrayList<>(remaining.getChildren()).getLast();
            Point buttonPosition = new Point(0, 0);
            clear.getContainer().convertFor(clear, buttonPosition);
            var screen = mc.screen;
            MouseCallback.EVENT.invoker().mouseDown(5, 5, 0); // Native fields may consume a focus change.
            check(mc.screen == screen, "Outside click changed the current menu");
            check(MouseCallback.EVENT.invoker().mouseDown(-buttonPosition.getX() + 5, -buttonPosition.getY() + 5, 0), "Replay mouse callback did not accept click");
            buttonPosition = new Point(0, 0);
            done.getContainer().convertFor(done, buttonPosition);
            check(MouseCallback.EVENT.invoker().mouseDown(-buttonPosition.getX() + 5, -buttonPosition.getY() + 5, 0), "Native Done click did not apply discard");
            check(processes.getChildren().isEmpty(), "Mouse callback did not dismiss recovery");
            check(mc.screen == screen, "Mouse click changed menu");
            check(Files.exists(root.resolve("immediate-start.mcpr.del")), "Rejected cache not retained");
            core.files.initialScan(core);
            check(processes.getChildren().isEmpty(), "Rescan repeats dismissed recovery");
            System.out.println("REPLAY PASS: " + checks + " checks; native saving panel, recovery rename, X/Done discard, unstarted caches and Replay mouse input");
            ReplaySmoke.finish(0);
        }
    }

    private static void seed(String name, boolean autoStart, boolean started, boolean backlog) throws Exception {
        var core = ReplayMod.instance;
        Path source = root.resolve("seed-source.mcpr");
        var replay = core.files.open(source);
        var metadata = new ReplayMetaData();
        metadata.setDate(System.currentTimeMillis());
        metadata.setMcVersion("1.21.1");
        metadata.setGenerator("Replay recovery smoke");
        metadata.setDuration(1);
        var listener = new PacketListener(core, null, source, replay, metadata);
        new GuiRecordingControls(core, listener, autoStart);
        var field = PacketListener.class.getDeclaredField("saveService");
        field.setAccessible(true);
        var executor = (ExecutorService) field.get(listener);
        if (!autoStart) listener.addMarker("_RM_START_CUT", 0);
        executor.submit(() -> {}).get(10, TimeUnit.SECONDS);
        CountDownLatch release = new CountDownLatch(1), entered = new CountDownLatch(1);
        try {
            if (backlog) {
                executor.submit(() -> {
                    entered.countDown();
                    try { release.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                });
                check(entered.await(10, TimeUnit.SECONDS), "Writer backlog did not begin");
            }
            if (started) {
                listener.addMarker("_RM_END_CUT", 10);
                if (!backlog) {
                    listener.addMarker("_RM_START_CUT", 20); // Pause after Start.
                    executor.submit(() -> {}).get(10, TimeUnit.SECONDS);
                }
            }
            check(ReplayRecordingState.neverStarted(source) == (!autoStart && !started), "Wrong live state: " + name);
            if (Boolean.getBoolean("replaySmoke.seed")) {
                System.out.println("REPLAY SEED PASS: forcibly terminating this test process with live, unstarted recording and open writer");
                ReplaySmoke.finish(0); // No close()/channelInactive()/normal exit.
            }
            Path temporary = ReplayRecordingState.temporaryDirectory(source);
            Path target = core.folders.getRecordingFolder().resolve(name + ".mcpr.tmp");
            try (var files = Files.walk(temporary)) {
                for (Path path : files.toList()) {
                    Path output = target.resolve(temporary.relativize(path));
                    if (Files.isDirectory(path)) Files.createDirectories(output);
                    else Files.copy(path, output);
                }
            }
        } finally {
            release.countDown();
            executor.shutdown();
            check(executor.awaitTermination(10, TimeUnit.SECONDS), "Writer did not finish");
            replay.close();
        }
    }

    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }
}
