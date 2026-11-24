// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.treesmoke;

import com.farcr.treephysics.api.util.FloodFillUtil;
import com.farcr.treephysics.api.util.TreeUtil;
import com.farcr.treephysics.index.TreePhysicsTags;
import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("tree_smoke")
public final class TreeSmoke {
    private static int checks, baselineMissing;
    private static int settlingTicks;
    private static ServerLevel pendingLevel;
    private static final String[] SPECIES = {"chestnut", "hazelnut", "pine_nut", "almond"};

    public TreeSmoke() {
        NeoForge.EVENT_BUS.addListener(TreeSmoke::run);
        NeoForge.EVENT_BUS.addListener(TreeSmoke::afterTick);
        Thread watchdog = new Thread(() -> {
            try { Thread.sleep(240_000); } catch (InterruptedException ignored) { return; }
            System.err.println("TREE FAIL: watchdog timeout"); finish(1);
        }, "tree-smoke-watchdog");
        watchdog.setDaemon(true); watchdog.start();
    }

    private static void run(ServerStartedEvent event) {
        try {
            boolean baseline = Boolean.getBoolean("treeSmoke.baseline");
            var level = event.getServer().overworld();
            String[][] pairs = {
                    {"minecraft:oak_leaves", "creategarnished:chestnut_leaves"},
                    {"minecraft:birch_leaves", "creategarnished:hazelnut_leaves"},
                    {"minecraft:spruce_leaves", "creategarnished:pine_nut_leaves"},
                    {"creategarnished:almond_leaves", "creategarnished:blossoming_almond_leaves"}};
            for (var pair : pairs) {
                var first = block(pair[0]).defaultBlockState();
                var second = block(pair[1]).defaultBlockState();
                check(TreeUtil.isLeaf(second), "native leaf tag: " + pair[1]);
                check(TreeUtil.isSameLeafType(first, second) == !baseline, "leaf grouping: " + pair[1]);
                check(TreeUtil.isSameLeafType(second, first) == !baseline, "reverse grouping: " + pair[1]);
            }
            check(!TreeUtil.isSameLeafType(block("creategarnished:almond_leaves").defaultBlockState(),
                    Blocks.SPRUCE_LEAVES.defaultBlockState()), "unrelated species remain separate");
            for (int i = 0; i < SPECIES.length; i++) generate(level, SPECIES[i], new BlockPos(64 + i * 64, 80, 64), 12345 + i);
            pendingLevel = level;
        } catch (Throwable failure) { failure.printStackTrace(); finish(1); }
    }

    private static void afterTick(ServerTickEvent.Post event) {
        if (pendingLevel == null || ++settlingTicks < 20) return;
        try {
            boolean baseline = Boolean.getBoolean("treeSmoke.baseline");
            for (int i = 0; i < SPECIES.length; i++) tree(pendingLevel, SPECIES[i], new BlockPos(64 + i * 64, 80, 64));
            if (baseline) check(baselineMissing > 0, "baseline must reproduce stranded leaves");
            System.out.println("TREE " + (baseline ? "BASELINE" : "PATCHED") + " PASS: " + checks
                    + " checks; native features, grouping and actual physics assembly; stranded=" + baselineMissing);
            finish(0);
        } catch (Throwable failure) { failure.printStackTrace(); finish(1); }
    }

    private static void generate(ServerLevel level, String species, BlockPos root, long seed) {
        // There are no players on this isolated server. Keep the canopy chunks
        // ticking so native scheduled leaf-distance updates can settle.
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            level.setChunkForced((root.getX() >> 4) + dx, (root.getZ() >> 4) + dz, true);
        level.setBlock(root.below(), Blocks.DIRT.defaultBlockState(), 3);
        var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .get(ResourceLocation.fromNamespaceAndPath("creategarnished", species + "_tree"));
        check(feature != null, "native configured tree: " + species);
        check(feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), root), "tree generated: " + species);
    }

    private static void tree(ServerLevel level, String species, BlockPos root) {
        Map<BlockPos, BlockState> leaves = new HashMap<>();
        for (var pos : BlockPos.betweenClosed(root.offset(-12, 0, -12), root.offset(12, 24, 12))) {
            var state = level.getBlockState(pos);
            if (TreeUtil.isLeaf(state)) leaves.put(pos.immutable(), state);
        }
        check(!leaves.isEmpty(), "generated leaves: " + species);
        check(leaves.values().stream().anyMatch(s -> BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("creategarnished")),
                "generated fruit leaves: " + species);
        var results = FloodFillUtil.findTreesAround(level, root);
        var found = new HashSet<BlockPos>();
        for (var result : results) found.addAll(result.getBlocks());
        int missing = (int) leaves.keySet().stream().filter(p -> !found.contains(p)).count();
        System.out.println("TREE DETECTION: " + species + " leaves=" + leaves.size() + " missing=" + missing);
        if (missing > 0) leaves.forEach((pos, state) -> {
            if (!found.contains(pos)) {
                System.out.println("TREE MISSING: " + pos + " " + state);
                for (var direction : net.minecraft.core.Direction.values())
                    System.out.println("TREE NEIGHBOR: " + direction + " " + level.getBlockState(pos.relative(direction)));
            }
        });
        if (!Boolean.getBoolean("treeSmoke.baseline")) check(missing == 0, "complete canopy detection: " + species);

        var subLevels = FloodFillUtil.trySplit(level, root);
        check(!subLevels.isEmpty(), "real physics tree created: " + species);
        Map<Block, Integer> physical = new HashMap<>();
        for (var subLevel : subLevels) {
            for (var pos : TreeUtil.plotIterator(subLevel)) {
                var state = level.getBlockState(pos);
                if (TreeUtil.isLeaf(state)) physical.merge(state.getBlock(), 1, Integer::sum);
            }
        }
        Map<Block, Integer> expected = new HashMap<>();
        leaves.values().forEach(state -> expected.merge(state.getBlock(), 1, Integer::sum));
        int stranded = (int) leaves.keySet().stream().filter(p -> TreeUtil.isLeaf(level.getBlockState(p))).count();
        System.out.println("TREE PHYSICS: " + species + " expected=" + expected + " physical=" + physical + " stranded=" + stranded);
        if (Boolean.getBoolean("treeSmoke.baseline")) baselineMissing += stranded;
        else {
            check(physical.equals(expected), "all leaf variants assembled: " + species);
            check(stranded == 0, "no stranded canopy: " + species);
        }
    }

    private static Block block(String id) { return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)); }
    private static void check(boolean value, String message) { checks++; if (!value) throw new AssertionError(message); }
    public static void finish(int code) {
        System.out.flush(); System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }
}
