// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.kitsmoke;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import com.zinzinc.chorefix.compat.SharedKitStore;
import com.zinzinc.chorefix.compat.FtbSharedKits;
import dev.ftb.mods.ftbessentials.kit.Kit;
import dev.ftb.mods.ftbessentials.kit.KitManager;
import dev.ftb.mods.ftbessentials.util.FTBEWorldData;
import dev.ftb.mods.ftblibrary.snbt.SNBT;
import dev.ftb.mods.ftblibrary.snbt.SNBTCompoundTag;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@Mod("kit_smoke")
public final class KitSmoke {
    private static int checks;
    private static final Path SHARED = FMLPaths.CONFIGDIR.get().resolve("zinzincfix/ftbessentials-kits.nbt");

    public KitSmoke() {
        NeoForge.EVENT_BUS.addListener(KitSmoke::run);
        Thread watchdog = new Thread(() -> {
            try { Thread.sleep(180_000); } catch (InterruptedException ignored) { return; }
            System.err.println("KIT FAIL: watchdog"); finish(1);
        }, "kit-smoke-watchdog"); watchdog.setDaemon(true); watchdog.start();
    }

    private static void run(ServerStartedEvent event) {
        try {
            var server = event.getServer();
            check(FTBEWorldData.instance != null, "native world data initialized");
            String phase = System.getProperty("kitSmoke.phase");
            switch (phase) {
                case "seed" -> seed(server);
                case "second" -> second(server);
                case "return" -> returning(server);
                default -> throw new AssertionError(phase);
            }
            System.out.println("KIT " + phase.toUpperCase() + " PASS: " + checks + " checks; actual world load and native kit mutations");
            finish(0);
        } catch (Throwable failure) { failure.printStackTrace(); finish(1); }
    }

    private static void seed(MinecraftServer server) throws Exception {
        var local = new SNBTCompoundTag(); var kits = new CompoundTag();
        kits.put("legacy", kit("legacy", 60).toNBT(server.registryAccess()));
        kits.put("unknown", unknown()); local.put("kits", kits);
        Path data = FTBEWorldData.instance.mkdirs("").resolve("data.snbt");
        check(SNBT.write(data, local), "legacy world file written");
        byte[] before = Files.readAllBytes(data);
        FTBEWorldData.instance.load();
        check(Arrays.equals(before, Files.readAllBytes(data)), "migration leaves old world file unchanged");
        check(KitManager.getInstance().get("legacy").isPresent(), "legacy kit loaded");
        check(read().getCompound("kits").getCompound("unknown").equals(unknown()), "unknown item data imported raw");
        KitManager.getInstance().addKit(kit("new", 120), false);
        check(read().getCompound("kits").contains("new"), "creation is persisted immediately");
        check(Files.isRegularFile(SHARED.resolveSibling(SHARED.getFileName() + ".bak")), "previous global state backed up");
        FTBEWorldData.instance.saveIfChanged();
        check(read().getCompound("kits").getCompound("unknown").equals(unknown()), "world save does not erase unknown global items");
        legacyDirectoryCheck(server);
        rawStoreChecks();
    }

    private static void legacyDirectoryCheck(MinecraftServer server) throws Exception {
        Path saves = FMLPaths.GAMEDIR.get().resolve("saves");
        Path old = saves.resolve("legacy-folder/ftbessentials/data.snbt"); Files.createDirectories(old.getParent());
        var kits = new CompoundTag(); kits.put("folder-kit", kit("folder-kit", 90).toNBT(server.registryAccess()));
        var data = new SNBTCompoundTag(); data.put("kits", kits); data.putString("unrelated_world_data", "do not migrate");
        check(SNBT.write(old, data), "native legacy save written"); byte[] before = Files.readAllBytes(old);
        // Exercise the same scanner that the first integrated-world load uses,
        // while keeping this fast regression on a dedicated test server.
        var scanner = FtbSharedKits.class.getDeclaredMethod("importLegacySaves", Path.class); scanner.setAccessible(true);
        scanner.invoke(null, saves);
        KitManager.getInstance().load(new CompoundTag(), server.registryAccess());
        check(KitManager.getInstance().get("folder-kit").isPresent(), "old save directories imported into shared manager");
        check(Arrays.equals(before, Files.readAllBytes(old)), "legacy directory import does not modify old save");
        check(!read().contains("unrelated_world_data"), "only kit definitions are shared");
    }

    private static void second(MinecraftServer server) throws Exception {
        // The native load in this fresh kit-b world has no data.snbt to read.
        check(!Files.exists(FTBEWorldData.instance.mkdirs("").resolve("data.snbt")), "new world has no local kit file");
        check(KitManager.getInstance().get("legacy").isPresent(), "another process/world sees legacy kit");
        verifyKit(KitManager.getInstance().get("new").orElseThrow(), 120);
        KitManager.getInstance().deleteKit("legacy");
        check(!read().getCompound("kits").contains("legacy"), "deletion persisted immediately");
        KitManager.getInstance().addKit(kit("new", 300), true);
        verifyKit(Kit.fromNBT("new", read().getCompound("kits").getCompound("new"), server.registryAccess()), 300);
        FTBEWorldData.instance.saveIfChanged();
    }

    private static void returning(MinecraftServer server) throws Exception {
        check(KitManager.getInstance().get("legacy").isEmpty(), "stale world snapshot cannot resurrect deleted kit");
        verifyKit(KitManager.getInstance().get("new").orElseThrow(), 300);
        CompoundTag state = read();
        check(state.getCompound("kits").getCompound("unknown").equals(unknown()), "unavailable item data survives world switches");
        check(state.getList("conflicts", 10).stream().anyMatch(tag -> tag instanceof CompoundTag c && c.getString("name").equals("new")
                && c.getCompound("kit").getLong("cooldown") == 120), "old conflicting kit version is archived");
        KitManager.getInstance().addKit(kit("legacy", 10), false);
        check(KitManager.getInstance().get("legacy").isPresent(), "deleted name can be explicitly recreated");
        check(read().getList("deleted", 8).stream().noneMatch(tag -> tag.getAsString().equals("legacy")), "recreation clears deletion marker");
        FTBEWorldData.instance.saveIfChanged();
    }

    private static Kit kit(String name, long cooldown) {
        var pick = new ItemStack(Items.DIAMOND_PICKAXE);
        pick.set(DataComponents.DAMAGE, 7); pick.set(DataComponents.CUSTOM_NAME, Component.literal("Persistent pick"));
        return Kit.deepCopy(name, List.of(new ItemStack(Items.DIAMOND, 4), pick), cooldown, true);
    }

    private static void verifyKit(Kit actual, long cooldown) {
        check(actual.getCooldown() == cooldown && actual.isAutoGrant(), "cooldown and auto-grant flags retained");
        var expected = kit("expected", cooldown).getItems();
        check(actual.getItems().size() == expected.size(), "item count retained");
        for (int i = 0; i < expected.size(); i++) check(ItemStack.matches(expected.get(i), actual.getItems().get(i)), "stack/components retained");
    }

    private static CompoundTag unknown() {
        var item = new CompoundTag(); item.putString("id", "missing_mod:item"); item.putInt("count", 1);
        var custom = new CompoundTag(); custom.putString("data", "retain-this");
        var components = new CompoundTag(); components.put("minecraft:custom_data", custom); item.put("components", components);
        var items = new ListTag(); items.add(item); var kit = new CompoundTag(); kit.put("items", items); kit.putLong("cooldown", 42);
        return kit;
    }

    private static CompoundTag read() throws Exception { return NbtIo.readCompressed(SHARED, NbtAccounter.unlimitedHeap()); }

    private static void rawStoreChecks() throws Exception {
        Path file = FMLPaths.CONFIGDIR.get().resolve("zinzincfix/corrupt-test.nbt");
        Files.writeString(file, "invalid existing data"); byte[] before = Files.readAllBytes(file);
        var store = new SharedKitStore(file); var local = new CompoundTag(); local.put("local", unknown());
        check(store.merge(local, "local-world").equals(local), "corrupt shared data retains usable local kits");
        try { store.put("new", unknown()); throw new AssertionError("corrupt file overwritten"); }
        catch (IllegalStateException expected) { }
        check(Arrays.equals(before, Files.readAllBytes(file)), "corrupt shared file preserved");
    }

    private static void check(boolean value, String message) { checks++; if (!value) throw new AssertionError(message); }
    private static void finish(int code) {
        System.out.flush(); System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }
}
