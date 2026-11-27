// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.playtimesmoke;

import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/** Three launches of the same instance: change a real GUI switch, then change it back. */
final class PatchScreenChecks {
    private final String phase = System.getProperty("patchScreenSmoke");
    private int step, wait;
    private long lastWrite;

    PatchScreenChecks() {
        if (phase != null) NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private void tick(ClientTickEvent.Post event) {
        try {
            var mc = Minecraft.getInstance();
            if (++wait > 1200) throw new AssertionError("Timeout at " + step);
            if (mc.getOverlay() != null) return;
            if (step == 0 && mc.screen instanceof TitleScreen title) {
                if (!Files.exists(mc.gameDirectory.toPath().resolve(".playtime-smoke"))) throw new AssertionError("fixture");
                step++;
                mc.setScreen(new SelectWorldScreen(title));
            } else if (step == 1 && mc.screen instanceof SelectWorldScreen selector) {
                boolean shown = selector.children().stream().anyMatch(w -> w instanceof StringWidget widget
                        && widget.getMessage().getContents() instanceof TranslatableContents c
                        && c.getKey().equals("zinzincfix.playtime.total"));
                if (shown == phase.equals("disabled")) throw new AssertionError("selector in " + phase);
                var total = mc.gameDirectory.toPath().resolve("data/zinzincfix/playtime.json");
                lastWrite = Files.getLastModifiedTime(total).toMillis();
                if (phase.equals("restored")) { finish(mc); return; }
                var container = ModList.get().getModContainerById("zinzincfix").orElseThrow();
                var factory = IConfigScreenFactory.getForMod(container.getModInfo()).orElseThrow();
                step++;
                mc.setScreen(factory.createScreen(container, new TitleScreen()));
            } else if (step == 2) {
                step++;
                press(mc, "zinzincfix.configuration.gameplay");
            } else if (step == 3) {
                step++;
                press(mc, "zinzincfix.configuration.gameplay.worldPlayTime");
                mc.screen.onClose();
            } else if (step == 4) {
                step++;
                mc.screen.onClose();
            } else if (step == 5) {
                var config = mc.gameDirectory.toPath().resolve("config/zinzincfix-patches.toml");
                String value = phase.equals("disabled") ? "true" : "false";
                if (!Files.readString(config).matches("(?s).*worldPlayTime\\s*=\\s*" + value + ".*"))
                    throw new AssertionError("GUI did not save " + value);
                if (phase.equals("disabled")) {
                    // The registry contains World Play Time; joining while the switch is off must leave the total alone.
                    step++;
                    mc.createWorldOpenFlows().openWorld("session", () -> { throw new AssertionError("open world"); });
                } else finish(mc);
            } else if (step == 6 && mc.player != null && mc.getSingleplayerServer().getTickCount() > 60) {
                step++;
                mc.level.disconnect();
                mc.disconnect();
                mc.setScreen(new TitleScreen());
            } else if (step == 7 && mc.screen instanceof TitleScreen) {
                var total = mc.gameDirectory.toPath().resolve("data/zinzincfix/playtime.json");
                if (Files.getLastModifiedTime(total).toMillis() != lastWrite) throw new AssertionError("disabled store wrote");
                finish(mc);
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            Runtime.getRuntime().halt(1);
        }
    }

    private static void press(Minecraft mc, String key) {
        var list = mc.screen.children().stream().filter(OptionsList.class::isInstance)
                .map(OptionsList.class::cast).findFirst().orElseThrow();
        String label = Component.translatable(key).getString();
        if (label.equals(key)) throw new AssertionError("untranslated " + key);
        for (ContainerEventHandler row : list.children()) {
            var widgets = row.children();
            if (widgets.stream().anyMatch(w -> w instanceof StringWidget s && s.getMessage().getString().contains(label))) {
                widgets.stream().filter(AbstractButton.class::isInstance).map(AbstractButton.class::cast)
                        .findFirst().orElseThrow().onPress();
                return;
            }
        }
        throw new AssertionError("Missing config row " + key + " in " + mc.screen.getClass());
    }

    private void finish(Minecraft mc) {
        step = 8;
        System.out.println("PATCH SCREEN PASS " + phase);
        mc.stop();
    }
}
