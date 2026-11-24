// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ReplayRecordingState {
    private static final String WAITING = "zinzincfix.waiting";
    private static final String STARTED = "zinzincfix.started";

    private ReplayRecordingState() {}

    public static Path temporaryDirectory(Path replay) {
        return replay.resolveSibling(replay.getFileName() + ".tmp");
    }

    public static void initialize(Path replay, boolean autoStart) {
        writeFlag(replay, autoStart ? STARTED : WAITING);
    }

    public static void started(Path replay) {
        writeFlag(replay, STARTED);
    }

    private static void writeFlag(Path replay, String flag) {
        try {
            // Outside "changed": ReplayStudio removes this with the temporary
            // directory, but never includes it in a saved .mcpr archive.
            Files.writeString(temporaryDirectory(replay).resolve(flag), "");
        } catch (IOException e) {
            LogUtils.getLogger().warn("ZinZincFix: could not persist Replay recording state for {}", replay, e);
        }
    }

    public static boolean neverStarted(Path replay) {
        Path temporary = temporaryDirectory(replay);
        // A saved replay/source can be an interrupted edit, not a new recording.
        if (Files.exists(replay) || Files.exists(temporary.resolve("source"))
                || Files.exists(temporary.resolve(STARTED))) return false;

        Path markers = temporary.resolve("changed/markers.json");
        boolean waiting = Files.exists(temporary.resolve(WAITING));
        if (!Files.exists(markers)) return waiting;
        try (var reader = Files.newBufferedReader(markers)) {
            var entries = JsonParser.parseReader(reader).getAsJsonArray();
            boolean initialCut = false;
            for (var entry : entries) {
                var marker = entry.getAsJsonObject();
                var value = marker.getAsJsonObject("value");
                var name = value.get("name");
                if (name == null || name.isJsonNull()) continue; // User bookmark.
                String text = name.getAsString();
                if (text.equals("_RM_END_CUT")) return false;
                if (text.equals("_RM_START_CUT")) {
                    if (marker.get("realTimestamp").getAsInt() != 0) return false;
                    initialCut = true;
                } else if (text.startsWith("_RM_")) {
                    return false; // Split/unknown control marker: keep recovery.
                }
            }
            // Also recognize pre-patch caches. Never infer this from today's
            // autoStartRecording setting or metadata duration (often still 0).
            return waiting || initialCut;
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().warn("ZinZincFix: could not inspect Replay markers for {}; keeping recovery", replay, e);
            return false;
        }
    }

    public static void dismiss(Path replay) throws IOException {
        Path temporary = temporaryDirectory(replay);
        Path destination = replay.resolveSibling(replay.getFileName() + ".del");
        for (int i = 1; Files.exists(destination); i++) {
            destination = replay.resolveSibling(replay.getFileName() + "." + i + ".mcpr.del");
        }
        // Use Replay's rejected-recovery convention, retaining the cache for
        // its normal two-day cleanup instead of deleting it at startup.
        Files.move(temporary, destination);
    }
}
