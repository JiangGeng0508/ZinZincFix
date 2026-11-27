// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client.playtime;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class StoreChecks {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        if (args.length > 1) {
            var worker = new PlayTimeStore(root, root.resolve("saves"));
            worker.open();
            for (int i = 0; i < 50; i++) worker.checkpoint(1);
            return;
        }
        Path dir = Files.createTempDirectory(root, "store-");
        Path saves = dir.resolve("saves");
        Path world = Files.createDirectories(saves.resolve("original"));
        Files.createFile(world.resolve("level.dat_old"));
        Path stats = Files.createDirectories(world.resolve("stats")).resolve("player.json");
        Files.writeString(stats, stat(120));
        Path data = Files.createDirectories(dir.resolve("data/zinzincfix"));
        Path file = data.resolve("playtime.json");
        Path lock = Files.createDirectory(data.resolve("playtime.lock"));
        var store = new PlayTimeStore(dir, saves);
        expectFailure(store::open);
        Files.writeString(stats, stat(140)); // A world save during a failed initial write.
        expectFailure(() -> store.checkpoint(20));
        Files.delete(lock);
        require(store.open() == 140, "retried import and pending interval");

        Files.writeString(file, "broken");
        var restarted = new PlayTimeStore(dir, saves);
        expectFailure(restarted::open);
        expectFailure(() -> restarted.checkpoint(5));
        require(Files.readString(file).equals("broken"), "damaged record preserved");
        Files.writeString(file, "{\"ticks\":140}");
        require(restarted.open() == 145, "repair retains pending ticks");

        String java = ProcessHandle.current().info().command().orElseThrow();
        var command = new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"),
                StoreChecks.class.getName(), dir.toString(), "worker").inheritIO();
        var first = command.start();
        var second = command.start();
        require(first.waitFor() == 0 && second.waitFor() == 0 && restarted.open() == 245,
                "two concurrent clients add all 100 increments");
        var empty = new PlayTimeStore(Files.createTempDirectory(root, "empty-"), dir.resolve("absent"));
        require(empty.open() == 0, "fresh instance without saves");
        System.out.println("PLAYTIME STORE PASS");
    }

    private static String stat(long ticks) {
        return "{\"stats\":{\"minecraft:custom\":{\"minecraft:play_time\":" + ticks + "}}}";
    }

    private interface Operation { void run() throws IOException; }

    private static void expectFailure(Operation op) throws IOException {
        try { op.run(); }
        catch (IOException expected) { return; }
        throw new AssertionError("Expected a storage error");
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
