// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.offgridsmoke;

import com.mojang.authlib.GameProfile;
import com.pockyl.diegesis.impl.client.ClientStations;
import com.pockyl.diegesis.impl.client.DiegesisClientRuntime;
import com.pockyl.diegesis.impl.client.focus.FocusController;
import com.pockyl.handson_delight.station.CuttingBoardStation;
import com.pockyl.handson_delight.station.KitchenBoard;
import dev.tazer.offgrid.client.ClientCells;
import dev.tazer.offgrid.client.OverlayGeometry;
import dev.tazer.offgrid.network.CellData;
import dev.tazer.offgrid.network.CellSync;
import dev.tazer.offgrid.network.OverlayData;
import dev.tazer.offgrid.world.Cell;
import dev.tazer.offgrid.world.Cells;
import dev.tazer.offgrid.world.Overlay;
import dev.tazer.offgrid.world.OverlayContext;
import dev.tazer.offgrid.world.OverlayHitResult;
import fr.madu59.fwa.FancyWorldAnimationsClient;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Matrix4f;

public final class OffgridChecks {
    private static final boolean PATCHED = System.getProperty("offgridSmoke.mode").equals("patched");
    private static int checks;
    private static final java.util.Set<Integer> rendered = new java.util.HashSet<>();
    private static BlockPos fwaPos;
    private static final Matrix4f beforeRender = new Matrix4f();
    static void run() throws Exception {
        Minecraft mc = Minecraft.getInstance();
        BlockPos base = mc.player.blockPosition().offset(6, 1, 0);
        for (String host : List.of("suppsquared:copper_plaque", "supplementaries:stick")) {
            board(base, host); base = base.east(3);
        }
        hostBoard(base); base = base.east(3);
        buttons(base); doors(base.east(3));
        server(base.above(3));
        fwaPos = base.east(3); fwa(fwaPos);
    }

    private static void hostBoard(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        var board = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("farmersdelight:cutting_board")).defaultBlockState();
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(pos, board, 2);
        var decoration = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("supplementaries:stick")).defaultBlockState();
        Cells.updateSilently(level, pos, old -> Cell.of(new Vec3(0.25, 0, 0), List.of(new Overlay(9, decoration, Vec3.ZERO, null))));
        var station = ClientStations.get().getOrCreate(CuttingBoardStation.TYPE, pos, Direction.NORTH);
        check(station.blockState().is(board.getBlock()), "board as host retains its own state");
        check(Math.abs(station.toWorld(0, 0, 0).x - pos.getX() - (PATCHED ? 0.25 : 0)) < 1.0E-6, "shifted host board uses the same scene offset path");
        Cells.updateSilently(level, pos, old -> Cell.EMPTY);
    }

    private static void board(BlockPos pos, String hostId) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        var level = mc.level;
        BlockState host = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(hostId)).defaultBlockState();
        check(!host.isAir(), "host registered: " + hostId);
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(pos, host, 2);
        var board = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("farmersdelight:cutting_board")).defaultBlockState();
        Vec3 offset = new Vec3(0.125, 0.25, 0.0);
        Overlay overlay = new Overlay(7, board, offset, null);
        Cells.updateSilently(level, pos, old -> Cell.of(null, List.of(overlay)));
        overlay.materialize(level, pos);
        check(OverlayContext.call(level, pos, overlay, () -> KitchenBoard.of(level.getBlockEntity(pos))) != null, "native board entity on layer");
        var station = ClientStations.get().getOrCreate(CuttingBoardStation.TYPE, pos, Direction.NORTH);
        check(station.blockState().is(board.getBlock()) == PATCHED, "station reads board layer instead of " + hostId);
        Vec3 actual = station.toWorld(0, 0, 0);
        var expected = PATCHED ? offset : Vec3.ZERO;
        check(actual.distanceTo(Vec3.atLowerCornerOf(pos).add(expected)) < 1.0E-6, "scene/UI point includes exactly one offset");
        var matrix = station.blockToWorld(new Matrix4d());
        check(Math.abs(matrix.m30() - pos.getX() - expected.x) < 1.0E-6
                && Math.abs(matrix.m31() - pos.getY() - expected.y) < 1.0E-6, "scene matrix agrees with UI point");
        var hit = new OverlayHitResult(Vec3.atLowerCornerOf(pos).add(offset).add(0.5, 0.1, 0.5), Direction.UP, pos, 7);
        InteractionResult used = DiegesisClientRuntime.onUseBlock(mc.player, InteractionHand.MAIN_HAND, hit);
        // Opening also checks the original player's reach, so place the player
        // near the test board before repeating the actual native entry point.
        if (used == null) {
            mc.player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() - 1);
            used = DiegesisClientRuntime.onUseBlock(mc.player, InteractionHand.MAIN_HAND, hit);
        }
        check((used == InteractionResult.SUCCESS) == PATCHED, "native Hands-On use handler opens overlay board");
        FocusController.get().reset(); mc.setScreen(null);
        check(OverlayContext.current() == null, "board scope restored");
        check(Cells.realState(level, pos).is(host.getBlock()), "host survives board interaction");
        Cells.updateSilently(level, pos, old -> Cell.EMPTY);
    }

    private static void buttons(BlockPos pos) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        mc.level.setBlock(pos, Blocks.OAK_SLAB.defaultBlockState(), 2);
        mc.level.setBlock(pos.south(), Blocks.STONE.defaultBlockState(), 2);
        BlockState button = Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL)
                .setValue(ButtonBlock.FACING, Direction.NORTH);
        Overlay first = new Overlay(11, button, new Vec3(-0.2, 0.5, 0), null);
        Overlay second = new Overlay(12, button, new Vec3(0.2, 0.5, 0), null);
        Cells.updateSilently(mc.level, pos, old -> Cell.of(null, List.of(first, second)));
        RemotePlayer player = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "OffgridProbe"));
        player.setId(123456789); player.setPos(pos.getX() + 0.3, pos.getY() - 0.5, pos.getZ() - 0.65);
        player.setOnGround(true); mc.level.addEntity(player);
        Vec3 point = dev.tazer.offgrid.world.OverlayShapes.centre(mc.level, pos, first);
        aim(player, point);
        var ray = player.pick(3.0, 1.0F, false);
        check(ray instanceof OverlayHitResult hit && hit.getOverlayId() == 11, "real ray distinguishes button layer: " + ray + " at " + point);
        List<Object> contacts = collect(player);
        check(!contacts.isEmpty() == PATCHED, "native passive ButtonPress finds overlay button");
        if (PATCHED) {
            Object target = contacts.getFirst().getClass().getMethod("target").invoke(contacts.getFirst());
            check(target != null, "contact retains native target identity");
            aim(player, dev.tazer.offgrid.world.OverlayShapes.centre(mc.level, pos, second));
            List<Object> next = collect(player);
            check(!next.isEmpty(), "retargeting same cell rescans immediately");
            Object nextTarget = next.getFirst().getClass().getMethod("target").invoke(next.getFirst());
            check(!target.equals(nextTarget), "same block type and cell retain distinct layer contact identities");
        }
        check(OverlayContext.current() == null, "contact scope restored");
        player.discard(); Cells.updateSilently(mc.level, pos, old -> Cell.EMPTY);
    }

    private static void doors(BlockPos pos) throws Exception {
        var mc = Minecraft.getInstance();
        mc.level.setBlock(pos, Blocks.OAK_SLAB.defaultBlockState(), 2);
        var state = Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.EAST);
        Overlay door = new Overlay(18, state, new Vec3(0, 0, 0.125), null);
        Cells.updateSilently(mc.level, pos, old -> Cell.of(null, List.of(door)));
        RemotePlayer player = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "DoorProbe"));
        player.setId(123456788); player.setPos(pos.getX() + 0.2, pos.getY(), pos.getZ() + 0.1);
        player.setOnGround(true); mc.level.addEntity(player);
        aim(player, player.getEyePosition().add(0, 0, -3));
        // Native door contacts require the handle in front of the torso,
        // while the head/eyes are free to look away.
        player.yBodyRot = 0; player.yBodyRotO = 0;
        check(!(player.pick(3, 1, false) instanceof OverlayHitResult), "passive door test is looking away from door");
        List<Object> contacts = collect(player, "doorhold.DoorHold");
        check(!contacts.isEmpty() == PATCHED, "nearby overlay door allows native passive contact without aiming");
        player.discard(); Cells.updateSilently(mc.level, pos, old -> Cell.EMPTY);
    }

    private static void fwa(BlockPos pos) {
        var mc = Minecraft.getInstance();
        mc.level.setBlock(pos, Blocks.OAK_SLAB.defaultBlockState(), 2);
        BlockState off = Blocks.STONE_BUTTON.defaultBlockState();
        BlockState on = off.setValue(ButtonBlock.POWERED, true);
        java.util.function.BiConsumer<BlockState, BlockState> sync = (a, b) -> ClientCells.applyCell(new CellSync(
                new CellData(pos.asLong(), null, List.of(new OverlayData(21, a, new Vec3(-0.25, 0.5, 0), null),
                        new OverlayData(22, b, new Vec3(0.25, 0.5, 0), null))), new int[0]));
        sync.accept(off, off); sync.accept(on, on);
        Overlay first = Cells.find(mc.level, pos, 21), second = Cells.find(mc.level, pos, 22);
        Object a = OverlayContext.call(mc.level, pos, first, () -> FancyWorldAnimationsClient.animations.getAt(pos));
        Object b = OverlayContext.call(mc.level, pos, second, () -> FancyWorldAnimationsClient.animations.getAt(pos));
        check((a != null && b != null && a != b) == PATCHED, "FWA has independent simultaneous layer animations");
        check(FancyWorldAnimationsClient.animations.getAt(pos) == null, "overlay animations do not replace host animation slot");
        int[] drawn = {0};
        new OverlayGeometry.Entry(pos, first, first.getState(), first.getOffset(), null).view(() -> drawn[0]++);
        check(drawn[0] == (PATCHED ? 0 : 1), "only active animated layer's static model is hidden");
        sync.accept(off, on);
        Object unchanged = OverlayContext.call(mc.level, pos, second, () -> FancyWorldAnimationsClient.animations.getAt(pos));
        check(unchanged == b, "reversing one button preserves its neighbor's animation");
        Object priorPrediction = OverlayContext.call(mc.level, pos, first, () -> FancyWorldAnimationsClient.animations.getAt(pos));
        check(dev.tazer.offgrid.world.Overlays.applyState(mc.level, pos, first, on, 2), "native predicted overlay update applied");
        Object predicted = OverlayContext.call(mc.level, pos, first, () -> FancyWorldAnimationsClient.animations.getAt(pos));
        check((predicted != null && predicted != priorPrediction) == PATCHED, "FWA receives client prediction before server echo");
        sync.accept(on, on);
        Object echoed = OverlayContext.call(mc.level, pos, first, () -> FancyWorldAnimationsClient.animations.getAt(pos));
        check(echoed == predicted, "unchanged server echo does not restart predicted animation");
        check(Cells.realState(mc.level, pos).is(Blocks.OAK_SLAB), "FWA preserves main slab");
        check(OverlayContext.current() == null, "FWA scope restored");
        mc.player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() - 2);
        aim(mc.player, Vec3.atCenterOf(pos));
    }

    public static void beforeRender(fr.madu59.fwa.rendering.AnimationRenderingContext context) {
        beforeRender.set(context.getPoseStack().last().pose());
    }

    public static void rendered(fr.madu59.fwa.anims.Animation animation, fr.madu59.fwa.rendering.AnimationRenderingContext context) {
        var frame = OverlayContext.current();
        if (frame == null || frame.getOverlay() == null || fwaPos == null || !animation.getPos().equals(fwaPos)) return;
        Vec3 offset = frame.getOverlay().getOffset();
        var matrix = context.getPoseStack().last().pose();
        Vec3 camera = context.getCameraPos();
        var expected = new Matrix4f(beforeRender).translate((float)(fwaPos.getX() - camera.x),
                (float)(fwaPos.getY() - camera.y), (float)(fwaPos.getZ() - camera.z))
                .translate((float)offset.x, (float)offset.y, (float)offset.z);
        check(matrix.equals(expected, 0.001F), "actual FWA render uses overlay translation exactly once; expected=" + expected + " actual=" + matrix);
        rendered.add(frame.getOverlay().getId());
    }

    public static void afterRendering() {
        check(PATCHED ? rendered.containsAll(List.of(21, 22)) : rendered.isEmpty(), "native renderer drew both independent layer animations");
        check(OverlayContext.current() == null, "render scope restored");
        System.out.println("OFFGRID " + System.getProperty("offgridSmoke.mode") + " PASS: " + checks + " checks");
    }

    private static void server(BlockPos pos) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        int serverChecks = mc.getSingleplayerServer().submit(() -> {
            var server = mc.getSingleplayerServer();
            var level = server.overworld();
            var player = server.getPlayerList().getPlayers().getFirst();
            Vec3 previous = player.position(); float yaw = player.getYRot(), pitch = player.getXRot();
            var manager = com.pockyl.diegesis.impl.server.StationManager.get(server);
            try {
                level.getChunkAt(pos);
                level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(pos, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("suppsquared:copper_plaque")).defaultBlockState(), 2);
                var board = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("farmersdelight:cutting_board")).defaultBlockState();
                Overlay overlay = new Overlay(31, board, new Vec3(0, 0.75, 0), null);
                Cells.updateSilently(level, pos, old -> Cell.of(null, List.of(overlay)));
                overlay.materialize(level, pos);
                Cells.sync(level, pos);
                player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() - 1.2);
                Vec3 point = dev.tazer.offgrid.world.OverlayShapes.centre(level, pos, overlay);
                Vec3 delta = point.subtract(player.getEyePosition());
                player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x, delta.z)));
                player.setXRot((float)-Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance())));
                var ray = player.pick(player.blockInteractionRange(), 1.0F, false);
                if (!(ray instanceof OverlayHitResult hit) || hit.getOverlayId() != 31) throw new AssertionError("server ray must identify the board layer: " + ray);
                boolean opened = manager.openWithoutChannelCheck(player, pos);
                if (opened != PATCHED) throw new AssertionError("server opens overlay board only with compatibility");
                int done = 2;
                if (opened) {
                    var active = manager.active(level, pos).orElseThrow();
                    if (!active.blockState().is(board.getBlock())) throw new AssertionError("server session must keep the board state");
                    manager.tick();
                    if (manager.active(level, pos).isEmpty()) throw new AssertionError("native canStay must not close overlay session on next tick");
                    Cells.updateSilently(level, pos, old -> Cell.EMPTY);
                    manager.tick();
                    if (manager.active(level, pos).isPresent()) throw new AssertionError("removing board layer must close session");
                    done += 3;
                }
                if (OverlayContext.current() != null) throw new AssertionError("server scopes leaked");
                return done + 1;
            } finally {
                manager.close(player, true);
                player.setPos(previous.x, previous.y, previous.z); player.setYRot(yaw); player.setXRot(pitch);
            }
        }).get(10, java.util.concurrent.TimeUnit.SECONDS);
        checks += serverChecks;
    }

    private static List<Object> collect(RemotePlayer player) throws Exception {
        return collect(player, "buttonpress.ButtonPress");
    }

    private static List<Object> collect(RemotePlayer player, String name) throws Exception {
        Class<?> frameType = Class.forName("strm.emfcompat.core.ik.IKFrame");
        Matrix4f transform = new Matrix4f().translation((float)player.getX(), (float)player.getY() + 1.5F, (float)player.getZ())
                .rotateY(-(float)Math.toRadians(player.yBodyRot)).scale(0.9375F, -0.9375F, -0.9375F);
        Object frame = frameType.getMethod("capture", Matrix4f.class, Vec3.class).invoke(null, transform, Vec3.ZERO);
        Class<?> contextType = Class.forName("strm.touchnmotion.interaction.InteractionContext");
        Constructor<?> ctor = contextType.getDeclaredConstructor(AbstractClientPlayer.class, frameType, long.class, double.class, Map.class, Map.class);
        ctor.setAccessible(true);
        Object context = ctor.newInstance(player, frame, System.nanoTime(), 0.05, new HashMap<>(), new HashMap<>());
        Method enter = contextType.getDeclaredMethod("enter", String.class); enter.setAccessible(true); enter.invoke(context, name.endsWith("ButtonPress") ? "ButtonPress" : "DoorHold");
        Class<?> provider = Class.forName("strm.touchnmotion." + name);
        List<Object> out = new ArrayList<>();
        provider.getMethod("collect", contextType, List.class).invoke(provider.getField("INSTANCE").get(null), context, out);
        return out;
    }

    private static void aim(AbstractClientPlayer player, Vec3 point) {
        Vec3 delta = point.subtract(player.getEyePosition());
        float yaw = (float)Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float pitch = (float)-Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance()));
        player.setYRot(yaw); player.yRotO = yaw; player.yBodyRot = yaw; player.yBodyRotO = yaw;
        player.yHeadRot = yaw; player.yHeadRotO = yaw; player.setXRot(pitch); player.xRotO = pitch;
        player.xo = player.getX(); player.yo = player.getY(); player.zo = player.getZ();
        player.xOld = player.getX(); player.yOld = player.getY(); player.zOld = player.getZ();
    }
    private static void check(boolean value, String name) {
        if (!value) throw new AssertionError(name); checks++;
    }
}
