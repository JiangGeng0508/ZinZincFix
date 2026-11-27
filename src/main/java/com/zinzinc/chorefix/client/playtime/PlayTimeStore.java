// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client.playtime;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.Reader;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.Set;

final class PlayTimeStore {
    private final Path file;
    private final Path saves;
    private final Path exclusions;
    // Keep the import snapshot if its first write fails. Retrying after a world save must
    // not import ticks that this process has already counted.
    private Long baseline;
    private boolean sourceKnown;
    private long pending;

    PlayTimeStore(Path gameDirectory, Path saves) {
        this.file = gameDirectory.resolve("data/zinzincfix/playtime.json");
        this.exclusions = gameDirectory.resolve("config/zinzincfix-playtime-exclude.txt");
        this.saves = saves;
    }

    // Called before entering a world or showing the selector. All callers share this store.
    synchronized long open() throws IOException {
        if (!sourceKnown) {
            if (Files.notExists(file)) baseline = importSaves();
            sourceKnown = true;
        }
        return sync();
    }

    synchronized void checkpoint(long ticks) throws IOException {
        if (!sourceKnown) return; // Import must precede the first live interval.
        pending = Math.addExact(pending, ticks);
        sync();
    }

    private long sync() throws IOException {
        Path directory = file.getParent();
        Files.createDirectories(directory);
        // Serialize the read/add/replace sequence across clients using the same instance.
        try (var channel = FileChannel.open(directory.resolve("playtime.lock"),
                StandardOpenOption.WRITE, StandardOpenOption.CREATE);
             var lock = channel.lock()) {
            long previous;
            boolean missing = false;
            try {
                previous = readTotal(file);
            } catch (NoSuchFileException absent) {
                missing = true;
                if (baseline == null) throw absent;
                previous = baseline;
            }
            long total = Math.addExact(previous, pending);
            if (missing || pending != 0) writeTotal(file, total);
            baseline = total;
            pending = 0;
            return total;
        } catch (ArithmeticException invalid) {
            throw new IOException("Playtime exceeds the supported range in " + file, invalid);
        }
    }

    private static long readTotal(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file)) {
            var json = JsonParser.parseReader(reader).getAsJsonObject();
            var ticks = json.get("ticks");
            if (ticks == null || !ticks.isJsonPrimitive() || !ticks.getAsJsonPrimitive().isNumber()) {
                throw new IOException("Missing numeric ticks in " + file);
            }
            long total = ticks.getAsBigDecimal().longValueExact();
            if (total < 0) throw new IOException("Negative playtime in " + file);
            return total;
        } catch (JsonParseException | IllegalStateException | ArithmeticException | NumberFormatException invalid) {
            throw new IOException("Invalid total in " + file, invalid);
        }
    }

    private static void writeTotal(Path file, long total) throws IOException {
        Path temp = Files.createTempFile(file.getParent(), "playtime-", ".tmp");
        try {
            Files.writeString(temp, "{\"ticks\": " + total + "}\n", StandardCharsets.UTF_8);
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private long importSaves() throws IOException {
        Set<String> excluded = new HashSet<>();
        try {
            for (String line : Files.readAllLines(exclusions)) {
                excluded.add(line.replaceFirst("^\uFEFF", "").strip());
            }
        } catch (NoSuchFileException absent) {
            // The optional UTF-8 file contains one save folder name per line.
        }
        long total = 0;
        if (Files.notExists(saves)) return total;
        try (var worlds = Files.newDirectoryStream(saves)) {
            for (Path world : worlds) {
                if (excluded.contains(world.getFileName().toString())
                        || !(Files.isRegularFile(world.resolve("level.dat"))
                        || Files.isRegularFile(world.resolve("level.dat_old")))) continue;
                Path stats = world.resolve("stats");
                if (!Files.isDirectory(stats)) continue;
                try (var players = Files.newDirectoryStream(stats, "*.json")) {
                    for (Path player : players) {
                        if (Files.isRegularFile(player)) total = Math.addExact(total, readPlayerTicks(player));
                    }
                }
            }
        } catch (DirectoryIteratorException failure) {
            throw failure.getCause();
        }
        return total;
    }

    private static long readPlayerTicks(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonObject stats = root.getAsJsonObject("stats");
            JsonObject custom = stats == null ? null : stats.getAsJsonObject("minecraft:custom");
            JsonElement ticks = custom == null ? null : custom.get("minecraft:play_time");
            return ticks == null ? 0 : Math.max(0, ticks.getAsBigDecimal().intValueExact());
        } catch (JsonParseException | IllegalStateException | ClassCastException | ArithmeticException
                 | NumberFormatException | UnsupportedOperationException invalid) {
            LogUtils.getLogger().warn("Skipping invalid playtime statistic in {}", file, invalid);
            return 0;
        }
    }
}
