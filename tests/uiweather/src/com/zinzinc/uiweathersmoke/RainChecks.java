// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.uiweathersmoke;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.util.LevelAccelerator;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import team.creative.creativecore.common.config.premade.IntMinMax;
import team.creative.enhancedvisuals.api.VisualCategory;
import team.creative.enhancedvisuals.client.VisualManager;
import team.creative.enhancedvisuals.common.handler.RainHandler;
import team.creative.enhancedvisuals.common.visual.VisualRegistry;
import static com.zinzinc.uiweathersmoke.Entrypoint.check;

public final class RainChecks {
    private static RainHandler handler;
    private static ClientSubLevel roof;
    private static BlockPos localCenter;
    private static Method height;

    public static void run() throws Exception {
        var mc = Minecraft.getInstance();
        mc.player.setPos(8.5, 70, 8.5);
        mc.level.setRainLevel(1);
        check(mc.level.isRainingAt(mc.player.blockPosition()), "native world detects rain in exposed plains");
        handler = (RainHandler) VisualRegistry.handlers().stream().filter(it -> it instanceof RainHandler).findFirst().orElseThrow();
        handler.amountDependOnAngle = false; handler.delay = new IntMinMax(1, 1); handler.amount = new IntMinMax(1, 1);
        handler.drop.disabled = false;
        height = LevelRenderer.class.getDeclaredMethod("sable$getSubLevelHeight", net.minecraft.world.level.Level.class, int.class, int.class, int.class);
        height.setAccessible(true);
        tick(true, "exposed rain adds native drops");
        var container = SubLevelContainer.getContainer(mc.level);
        roof = (ClientSubLevel) container.allocateNewSubLevel(new Pose3d());
        var plot = roof.getPlot(); localCenter = plot.getCenterBlock().atY(80);
        plot.newEmptyChunk(new net.minecraft.world.level.ChunkPos(localCenter));
        roof.logicalPose().rotationPoint().set(localCenter.getX() + .5, 80.5, localCenter.getZ() + .5);
        roof.logicalPose().position().set(8.5, 80.5, 8.5);
        plot.setBoundingBox(new BoundingBox3i(localCenter.offset(-2, 0, -2), localCenter.offset(2, 0, 2)));
        fill(Blocks.STONE.defaultBlockState());
        check(new LevelAccelerator(mc.level).getBlockState(localCenter).is(Blocks.STONE), "real Sable plot contains roof blocks");
        check(mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, 8, 8) < 70 && mc.level.isRainingAt(mc.player.blockPosition()), "physical roof is absent from vanilla rain heightmap");
        check(column(8, 8) > 71, "Sable renderer rain column detects physical roof");
        tick(Entrypoint.BASELINE, "physical roof exposure agrees with rain particles");
        if (!Entrypoint.BASELINE) {
            var timer = RainHandler.class.getDeclaredField("timer"); timer.setAccessible(true); timer.setInt(handler, 7);
            handler.tick(mc.player);
            check(timer.getInt(handler) == 0, "shelter resets EV timer through its native else branch");
        }
        roof.logicalPose().orientation().rotationZ(Math.toRadians(25)); roof.forceUpdateBounds();
        check(column(8, 8) > 71, "rotated physical roof blocks Sable rain column");
        tick(Entrypoint.BASELINE, "rotated roof stops new drops");
        roof.logicalPose().position().add(20, 0, 0); roof.forceUpdateBounds();
        check(column(8, 8) == Integer.MIN_VALUE, "moving roof away exposes original column");
        tick(true, "drops resume after roof moves away");
        mc.player.setPos(28.5, 70, 8.5);
        check(column(28, 8) > 71, "rain shelter follows moved roof");
        tick(Entrypoint.BASELINE, "moved roof shelters player at new position");
        roof.logicalPose().orientation().identity(); roof.forceUpdateBounds();
        fill(Blocks.TORCH.defaultBlockState());
        check(column(28, 8) == Integer.MIN_VALUE, "nonblocking roof retains Sable exposure rules");
        tick(true, "nonblocking blocks permit EV drops");
        fill(Blocks.WATER.defaultBlockState());
        check(column(28, 8) > 71, "fluid roof follows Sable rain blocking rules");
        tick(Entrypoint.BASELINE, "fluid roof stops new drops");
        mc.level.setRainLevel(0);
        tick(false, "dry weather never gains rain drops");
        mc.level.setRainLevel(1);
        roof.logicalPose().position().add(20, 0, 0); roof.forceUpdateBounds();
        for (var pos : BlockPos.betweenClosed(new BlockPos(26, 80, 6), new BlockPos(30, 80, 10))) mc.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
        check(!mc.level.isRainingAt(mc.player.blockPosition()), "vanilla roof still shelters player");
        tick(false, "vanilla shelter stays unchanged");
        mc.player.setPos(8.5, 70, 8.5);
        tick(true, "returning outside resumes original EV effects");
        Entrypoint.pass();
    }

    private static void fill(BlockState state) {
        var level = Minecraft.getInstance().level;
        var chunk = level.getChunk(new net.minecraft.world.level.ChunkPos(localCenter).x, new net.minecraft.world.level.ChunkPos(localCenter).z);
        for (var pos : BlockPos.betweenClosed(localCenter.offset(-2, 0, -2), localCenter.offset(2, 0, 2))) chunk.setBlockState(pos, state, false);
        roof.forceUpdateBounds();
    }
    private static int column(int x, int z) throws Exception { return (int) height.invoke(null, Minecraft.getInstance().level, x, 1, z); }
    private static void tick(boolean drops, String label) throws Exception {
        var timer = RainHandler.class.getDeclaredField("timer"); timer.setAccessible(true); timer.setInt(handler, 0);
        var delay = RainHandler.class.getDeclaredField("nextDelay"); delay.setAccessible(true); delay.setInt(handler, 1);
        long before = count(); handler.tick(Minecraft.getInstance().player); long after = count();
        check(after - before == (drops ? 1 : 0), label + " (new drops=" + (after - before) + ")");
    }
    private static long count() {
        var visuals = VisualManager.visuals(VisualCategory.particle);
        return visuals == null ? 0 : visuals.stream().filter(it -> it.handler == handler).count();
    }
}
