// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.uiweathersmoke;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.ClientCommandHandler;
import static com.zinzinc.uiweathersmoke.Entrypoint.check;

public final class ChatChecks {
    public static void run() throws Exception {
        var mc = Minecraft.getInstance();
        var chat = mc.gui.getChat();
        var snapshot = chat.storeState();
        var messages = chat.getClass().getDeclaredField("allMessages"); messages.setAccessible(true);
        var lines = chat.getClass().getDeclaredField("trimmedMessages"); lines.setAccessible(true);
        try {
            chat.addRecentChat("sent message to retain");
            var history = java.util.List.copyOf(chat.getRecentChat());
            for (String command : new String[]{"clearchat", "zinzincfix clearchat"}) {
                chat.addMessage(Component.literal("received test message"));
                check(!((java.util.List<?>) messages.get(chat)).isEmpty(), "received chat fixture is present");
                check(ClientCommandHandler.getDispatcher().getRoot().getChild(command.split(" ")[0]) != null,
                        "client command is registered and available for completion");
                check(ClientCommandHandler.getDispatcher().getRoot().getChild(command.split(" ")[0])
                        .canUse(ClientCommandHandler.getSource().withPermission(0)), "clear chat is available without operator permissions");
                check(ClientCommandHandler.runCommand(command), "clear chat is consumed on the client");
                check(((java.util.List<?>) messages.get(chat)).isEmpty() && ((java.util.List<?>) lines.get(chat)).isEmpty(),
                        "clear chat removes received messages and displayed lines without feedback");
                check(java.util.List.copyOf(chat.getRecentChat()).equals(history), "sent command history is retained like F3+D");
            }
            chat.addMessage(Component.literal("new message after clear"));
            check(((java.util.List<?>) messages.get(chat)).size() == 1, "new chat messages display after clearing");
        } finally { chat.restoreState(snapshot); }
    }
}
