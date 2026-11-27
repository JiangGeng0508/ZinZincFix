// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.prelaunch;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import com.electronwill.nightconfig.toml.TomlWriter;
import com.zinzinc.chorefix.config.Patch;

import javax.swing.JOptionPane;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipFile;

public final class Prelaunch {
    private static final String TARGET = "xaeros_playerposition", DEPENDENCY = "xaerominimap";
    private static final List<String> OVERRIDES = List.of("-" + DEPENDENCY, "+" + DEPENDENCY);

    private Prelaunch() {}

    public static void main(String[] args) {
        if (args.length == 0) throw new IllegalArgumentException("Usage: java -jar zinzincfix-prelaunch.jar <instance> [--sync-only] [--no-dialog]");
        Path instance = Path.of(args[0]).toAbsolutePath().normalize();
        boolean syncOnly = List.of(args).contains("--sync-only");
        boolean noDialog = List.of(args).contains("--no-dialog");
        try {
            var disabled = disabledPatches(instance);
            synchronize(instance, !disabled.contains(Patch.XAERO_DEPENDENCY));
            if (!syncOnly) {
                try (var paths = Files.list(instance.resolve("mods"))) {
                    for (Path jar : paths.filter(Prelaunch::enabledJar).toList())
                        CslPatcher.configure(instance, jar, !disabled.contains(Patch.SKIN_LOADER_GUARD));
                }
            }
        } catch (Exception failure) {
            failure.printStackTrace();
            if (!noDialog && !java.awt.GraphicsEnvironment.isHeadless()) {
                JOptionPane.showMessageDialog(null,
                        "ZinZincFix 启动前修复失败：\n" + failure.getMessage()
                                + "\n请查看 logs/zinzincfix-prelaunch.log，并取消本次启动。",
                        "ZinZincFix 启动前检查", JOptionPane.ERROR_MESSAGE);
            }
            System.exit(1);
        }
    }

    private static Set<Patch> disabledPatches(Path instance) throws Exception {
        Path config = instance.resolve("config");
        Path defaults = instance.resolve("defaultconfigs");
        Path fml = config.resolve("fml.toml");
        if (Files.notExists(config.resolve(Patch.FILE)) && Files.exists(fml)) {
            Object configured = parse(Files.readString(fml)).get("defaultConfigPath");
            if (configured instanceof String path) defaults = instance.resolve(path);
        }
        return Patch.readDisabled(config, defaults);
    }

    public static boolean synchronize(Path instance) throws Exception {
        return synchronize(instance, !disabledPatches(instance).contains(Patch.XAERO_DEPENDENCY));
    }

    private static Set<String> activeIds(Path instance) throws Exception {
        Set<String> ids = new HashSet<>();
        try (var paths = Files.list(instance.resolve("mods"))) {
            for (Path path : paths.filter(Prelaunch::enabledJar).toList()) {
                try (var jar = new ZipFile(path.toFile())) {
                    for (String name : List.of("META-INF/neoforge.mods.toml", "META-INF/mods.toml")) {
                        var entry = jar.getEntry(name);
                        if (entry == null) continue;
                        CommentedConfig metadata;
                        try (var input = jar.getInputStream(entry)) {
                            metadata = parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
                        }
                        Object mods = metadata.get("mods");
                        if (mods instanceof List<?> list) for (Object mod : list) {
                            if (mod instanceof Config config && config.get("modId") instanceof String id) ids.add(id);
                        }
                        break;
                    }
                }
            }
        }
        return ids;
    }

    private static boolean synchronize(Path instance, boolean automatic) throws Exception {
        Set<String> ids = automatic ? activeIds(instance) : Set.of();
        Path configPath = instance.resolve("config/fml.toml");
        byte[] original = Files.exists(configPath) ? Files.readAllBytes(configPath) : new byte[0];
        String originalText = new String(original, StandardCharsets.UTF_8);
        CommentedConfig document = parse(originalText);
        Config table = document.get("dependencyOverrides");
        boolean enabled = ids.contains(TARGET) && ids.contains(DEPENDENCY);
        if (table == null) {
            if (!enabled) return false;
            table = document.createSubConfig();
            document.set("dependencyOverrides", table);
        }
        Object existing = table.get(TARGET);
        if (!automatic && !OVERRIDES.equals(existing)) return false;
        if (existing != null && (!(existing instanceof List<?> list) || !OVERRIDES.containsAll(list))) {
            throw new IllegalStateException("Custom dependency overrides for " + TARGET + "; preserve and merge them manually");
        }
        if (enabled) {
            if (OVERRIDES.equals(existing)) {
                System.out.println("Xaero dependency overrides already match enabled mods");
                return false;
            }
            table.set(TARGET, OVERRIDES);
        } else {
            if (existing == null) return false;
            table.remove(TARGET);
        }
        var output = new StringWriter();
        var writer = new TomlWriter();
        writer.setNewline(originalText.contains("\r\n") ? "\r\n" : "\n");
        writer.write(document, output);
        String serialized = output.toString();
        parse(serialized); // Validate before replacing the real file.
        if (originalText.startsWith("\ufeff")) serialized = "\ufeff" + serialized;
        Files.createDirectories(configPath.getParent());
        if (Files.exists(configPath)) backup(instance, configPath);
        replace(configPath, serialized.getBytes(StandardCharsets.UTF_8));
        System.out.println((enabled ? "Enabled" : "Removed") + " Xaero dependency overrides: " + configPath);
        return true;
    }

    private static boolean enabledJar(Path path) {
        return Files.isRegularFile(path) && path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar");
    }

    private static CommentedConfig parse(String text) {
        return new TomlParser().parse(new StringReader(text.startsWith("\ufeff") ? text.substring(1) : text));
    }

    static void backup(Path instance, Path file) throws Exception {
        Path directory = instance.resolve("zinzincfix-backups/prelaunch");
        Files.createDirectories(directory);
        Path backup = directory.resolve(file.getFileName() + "." + Instant.now().toString().replace(':', '-') + ".bak");
        Files.copy(file, backup);
        System.out.println("Backup: " + backup);
    }

    static void replace(Path target, byte[] bytes) throws Exception {
        Path temporary = Files.createTempFile(target.getParent(), "zinzincfix-", ".tmp");
        try {
            Files.write(temporary, bytes);
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
