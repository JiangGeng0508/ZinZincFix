// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.compat;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/** Persists raw kit definitions so another world's registry cannot erase item data. */
public final class SharedKitStore {
    private final Path path;
    public SharedKitStore(Path path) { this.path = path; }

    public synchronized CompoundTag merge(CompoundTag local, String source) {
        try {
            CompoundTag state = read();
            CompoundTag before = state.copy();
            CompoundTag kits = state.getCompound("kits");
            Set<String> deleted = deleted(state);
            ListTag conflicts = state.getList("conflicts", Tag.TAG_COMPOUND);
            for (String name : local.getAllKeys()) {
                if (deleted.contains(name)) continue;
                if (!kits.contains(name)) kits.put(name, local.get(name).copy());
                else if (!kits.get(name).equals(local.get(name))) {
                    CompoundTag conflict = new CompoundTag();
                    conflict.putString("name", name); conflict.putString("source", source);
                    conflict.put("kit", local.get(name).copy());
                    if (!conflicts.contains(conflict)) conflicts.add(conflict);
                }
            }
            state.put("kits", kits); state.put("conflicts", conflicts);
            if (!state.equals(before)) write(state);
            return kits.copy();
        } catch (IOException failure) {
            // Keep the old file and the world's usable definitions. Writes also
            // refuse to replace an unreadable shared file.
            LogUtils.getLogger().error("Could not read shared kits at {}; using this world's kits", path, failure);
            return local.copy();
        }
    }

    public synchronized void put(String name, CompoundTag kit) {
        try {
            CompoundTag state = read();
            CompoundTag kits = state.getCompound("kits"); kits.put(name, kit.copy()); state.put("kits", kits);
            Set<String> deleted = deleted(state); deleted.remove(name); setDeleted(state, deleted);
            write(state);
        } catch (IOException failure) { throw new IllegalStateException("Could not persist shared kit " + name, failure); }
    }

    public synchronized void delete(String name) {
        try {
            CompoundTag state = read();
            CompoundTag kits = state.getCompound("kits"); kits.remove(name); state.put("kits", kits);
            Set<String> deleted = deleted(state); deleted.add(name); setDeleted(state, deleted);
            write(state);
        } catch (IOException failure) { throw new IllegalStateException("Could not persist kit deletion " + name, failure); }
    }

    private CompoundTag read() throws IOException {
        if (!Files.exists(path)) {
            CompoundTag empty = new CompoundTag(); empty.putInt("version", 1); empty.put("kits", new CompoundTag());
            return empty;
        }
        CompoundTag state = NbtIo.readCompressed(path, NbtAccounter.create(64L * 1024 * 1024));
        if (state.getInt("version") != 1 || !state.contains("kits", Tag.TAG_COMPOUND))
            throw new IOException("Unsupported shared kit format");
        return state;
    }

    private static Set<String> deleted(CompoundTag state) {
        Set<String> names = new HashSet<>();
        for (Tag name : state.getList("deleted", Tag.TAG_STRING)) names.add(name.getAsString());
        return names;
    }

    private static void setDeleted(CompoundTag state, Set<String> names) {
        ListTag deleted = new ListTag(); names.stream().sorted().forEach(name -> deleted.add(StringTag.valueOf(name)));
        state.put("deleted", deleted);
    }

    private void write(CompoundTag state) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), "kits-", ".tmp");
        try {
            NbtIo.writeCompressed(state, temporary);
            if (Files.exists(path)) Files.copy(path, path.resolveSibling(path.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
            try { Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }
}
