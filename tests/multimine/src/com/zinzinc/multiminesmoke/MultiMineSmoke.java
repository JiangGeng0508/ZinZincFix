// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.multiminesmoke;

import atomicstryker.multimine.client.MultiMineClient;
import atomicstryker.multimine.common.PartiallyMinedBlock;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;

@Mod("multimine_smoke")
public final class MultiMineSmoke {
    private boolean started;
    private BlockPos first, second;
    private float saved, savedSecond;
    private int step, ticks, held, delay;

    public MultiMineSmoke() {
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private void tick(ClientTickEvent.Post event) {
        try {
            var mc = Minecraft.getInstance();
            if (mc.getOverlay() != null || step == 7) return;
            require(++ticks < 2600, "timeout at step " + step);
            if (!started && mc.screen instanceof TitleScreen) {
                require(Files.exists(mc.gameDirectory.toPath().resolve(".multimine-smoke")), "isolated fixture");
                started = true;
                var settings = new LevelSettings("Multi Mine probe", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                        true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("mining-" + System.nanoTime(), settings,
                        new WorldOptions(12345, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                                .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
                return;
            }
            if (mc.player == null || mc.getSingleplayerServer() == null || mc.player.tickCount < 25) return;
            switch (step) {
                case 0 -> {
                    first = mc.player.blockPosition().east().above();
                    second = mc.player.blockPosition().west().above();
                    var server = mc.getSingleplayerServer();
                    var uuid = mc.player.getUUID();
                    server.execute(() -> {
                        var player = server.getPlayerList().getPlayer(uuid);
                        player.serverLevel().setBlockAndUpdate(first, Blocks.STONE.defaultBlockState());
                        player.serverLevel().setBlockAndUpdate(second, Blocks.STONE.defaultBlockState());
                        player.getInventory().setItem(0, new ItemStack(Items.STONE_PICKAXE));
                    });
                    step++;
                }
                case 1 -> {
                    if (!mc.level.getBlockState(first).is(Blocks.STONE)
                            || !mc.level.getBlockState(second).is(Blocks.STONE)
                            || !mc.player.getMainHandItem().is(Items.STONE_PICKAXE)) return;
                    if (Boolean.getBoolean("multiMineSmoke.coasterHold")) simulateCoasterHold(mc);
                    require(mc.gameMode.startDestroyBlock(first, Direction.WEST), "start stone A");
                    step++;
                }
                case 2 -> {
                    mc.gameMode.continueDestroyBlock(first, Direction.WEST);
                    if (++held < 4) return;
                    saved = cache(first);
                    System.out.println("MULTIMINE A progress=" + progress(mc) + " cache=" + saved
                            + " reflected field=" + field(MultiMineClient.class, "vanillaDestroyProgressField")
                                    .get(MultiMineClient.instance()));
                    require(saved > 0 && Math.abs(saved - progress(mc)) < 0.0001f, "stone A progress recorded");
                    mc.gameMode.stopDestroyBlock();
                    require(hasCrack(mc, first), "stone A crack survives mining interruption");
                    step++;
                    held = 0;
                }
                case 3 -> {
                    if (++delay < 5) return;
                    require(mc.gameMode.startDestroyBlock(second, Direction.EAST), "start stone B");
                    step++;
                }
                case 4 -> {
                    mc.gameMode.continueDestroyBlock(second, Direction.EAST);
                    if (++held < 2) return;
                    savedSecond = cache(second);
                    require(savedSecond > 0 && savedSecond < saved, "stone B independently tracked");
                    mc.gameMode.stopDestroyBlock();
                    require(hasCrack(mc, second), "stone B crack survives mining interruption");
                    step++;
                }
                case 5 -> {
                    require(mc.gameMode.startDestroyBlock(first, Direction.WEST), "restart stone A");
                    mc.gameMode.continueDestroyBlock(first, Direction.WEST);
                    require(progress(mc) >= saved, "stone A resumes " + saved + ", actual " + progress(mc));
                    mc.gameMode.stopDestroyBlock();
                    step++;
                }
                case 6 -> {
                    require(mc.gameMode.startDestroyBlock(second, Direction.EAST), "restart stone B");
                    mc.gameMode.continueDestroyBlock(second, Direction.EAST);
                    require(Math.abs(progress(mc) - savedSecond) < 0.0001f, "stone B resumes separately");
                    step++;
                    System.out.println("MULTIMINE PASS");
                    mc.stop();
                }
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            Runtime.getRuntime().halt(1);
        }
    }

    private static float progress(Minecraft mc) throws Exception {
        return field(MultiPlayerGameMode.class, "destroyProgress").getFloat(mc.gameMode);
    }

    private static boolean hasCrack(Minecraft mc, BlockPos pos) throws Exception {
        @SuppressWarnings("unchecked")
        var destroying = (Map<Object, Object>) field(LevelRenderer.class, "destroyingBlocks")
                .get(field(ClientLevel.class, "levelRenderer").get(mc.level));
        for (Object progress : destroying.values()) {
            if (pos.equals(progress.getClass().getMethod("getPos").invoke(progress))) return true;
        }
        return false;
    }

    private void simulateCoasterHold(Minecraft mc) throws Exception {
        // The real coaster mixin posts CLIENT_HOLD after advancing its own float,
        // even though vanilla currently has no mining target or progress.
        var curveProgress = field(MultiPlayerGameMode.class, "simulatedcoasters$curveMineProgress");
        require(progress(mc) == 0 && !mc.gameMode.isDestroying(), "vanilla has no active mining target");
        try {
            curveProgress.setFloat(mc.gameMode, 0.125f);
            CommonHooks.onClientMineHold(mc.player, first.offset(0, 1, 0), Direction.DOWN);
            System.out.println("MULTIMINE foreign hold reflection="
                    + field(MultiMineClient.class, "vanillaDestroyProgressField").get(MultiMineClient.instance()));
        } finally {
            curveProgress.setFloat(mc.gameMode, 0);
        }
    }

    private static float cache(BlockPos pos) throws Exception {
        var entries = (PartiallyMinedBlock[]) field(MultiMineClient.class, "partiallyMinedBlocksArray")
                .get(MultiMineClient.instance());
        return (float) Arrays.stream(entries).filter(b -> b != null && b.getPos().equals(pos))
                .mapToDouble(PartiallyMinedBlock::getProgress).findFirst().orElse(0);
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
