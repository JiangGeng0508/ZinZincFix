// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import com.mojang.logging.LogUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLPaths;

public final class FtbSharedKits {
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("zinzincfix/ftbessentials-kits.nbt");
    private static final SharedKitStore STORE = new SharedKitStore(FILE);
    private FtbSharedKits() {}

    public static CompoundTag merge(CompoundTag local) {
        MinecraftServer server = server();
        if (server == null) return local.copy();
        String source = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
        boolean firstImport = !Files.exists(FILE);
        CompoundTag merged = STORE.merge(local, source);
        if (firstImport && Files.isRegularFile(FILE) && !server.isDedicatedServer()) {
            importLegacySaves(FMLPaths.GAMEDIR.get().resolve("saves"));
            return STORE.merge(new CompoundTag(), source);
        }
        return merged;
    }

    private static void importLegacySaves(Path saves) {
        if (!Files.isDirectory(saves)) return;
        try (var directories = Files.list(saves)) {
            for (Path directory : directories.filter(Files::isDirectory).sorted().toList()) {
                Path file = directory.resolve("ftbessentials/data.snbt");
                if (!Files.isRegularFile(file)) continue;
                try {
                    CompoundTag legacy = (CompoundTag) Api.READ_SNBT.invoke(null, file);
                    if (legacy != null && legacy.contains("kits", 10))
                        STORE.merge(legacy.getCompound("kits"), directory.getFileName().toString());
                } catch (ReflectiveOperationException failure) {
                    LogUtils.getLogger().warn("Could not import legacy kits from {}; file retained", file, failure);
                }
            }
        } catch (java.io.IOException failure) {
            LogUtils.getLogger().warn("Could not scan legacy kit saves at {}", saves, failure);
        }
    }

    public static void added(Object kit) {
        try {
            String name = (String) Api.KIT_NAME.invoke(kit);
            CompoundTag definition = (CompoundTag) Api.KIT_NBT.invoke(kit, server().registryAccess());
            STORE.put(name, definition);
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException("Could not serialize FTB kit", failure); }
    }

    public static void deleted(String name) { STORE.delete(name); }

    public static void loadEmpty(MinecraftServer server) {
        try { Api.LOAD.invoke(Api.MANAGER.invoke(null), new CompoundTag(), server.registryAccess()); }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException("Could not load shared FTB kits", failure); }
    }

    private static MinecraftServer server() {
        try {
            Object world = Api.WORLD.get(null);
            return world instanceof FtbKitWorldAccess access ? access.zinzincfix$kitServer() : null;
        }
        catch (IllegalAccessException failure) { throw new IllegalStateException(failure); }
    }

    private static final class Api {
        static final Field WORLD;
        static final Method MANAGER, LOAD, KIT_NAME, KIT_NBT, READ_SNBT;
        static {
            try {
                WORLD = Class.forName("dev.ftb.mods.ftbessentials.util.FTBEWorldData").getField("instance");
                Class<?> manager = Class.forName("dev.ftb.mods.ftbessentials.kit.KitManager");
                MANAGER = manager.getMethod("getInstance");
                LOAD = manager.getMethod("load", CompoundTag.class, HolderLookup.Provider.class);
                Class<?> kit = Class.forName("dev.ftb.mods.ftbessentials.kit.Kit");
                KIT_NAME = kit.getMethod("getKitName"); KIT_NBT = kit.getMethod("toNBT", HolderLookup.Provider.class);
                READ_SNBT = Class.forName("dev.ftb.mods.ftblibrary.snbt.SNBT").getMethod("read", Path.class);
            } catch (ReflectiveOperationException failure) { throw new ExceptionInInitializerError(failure); }
        }
    }
}
