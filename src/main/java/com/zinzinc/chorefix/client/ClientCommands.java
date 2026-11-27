// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import com.zinzinc.chorefix.config.ActivePatches;
import com.zinzinc.chorefix.config.Patch;
import com.zinzinc.chorefix.ZinZincFix;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

@EventBusSubscriber(modid = ZinZincFix.MODID, value = Dist.CLIENT)
public final class ClientCommands {
    private ClientCommands() {}

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        if (!ActivePatches.enabled(Patch.CLEAR_CHAT)) return;
        var clear = Commands.literal("clearchat").executes(context -> {
            // Match F3+D: clear displayed/received messages, retain sent history.
            Minecraft.getInstance().gui.getChat().clearMessages(false);
            return 1;
        });
        event.getDispatcher().register(Commands.literal("zinzincfix").then(clear));
        event.getDispatcher().register(clear);
    }
}
