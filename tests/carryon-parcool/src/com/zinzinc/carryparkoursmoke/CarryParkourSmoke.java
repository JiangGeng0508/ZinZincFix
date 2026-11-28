// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.carryparkoursmoke;

import com.alrex.parcool.api.unstable.action.ParCoolActionEvent;
import com.alrex.parcool.client.animation.impl.CrawlAnimator;
import com.alrex.parcool.common.action.impl.ChargeJump;
import com.alrex.parcool.common.action.impl.Crawl;
import com.alrex.parcool.common.attachment.client.Animation;
import com.alrex.parcool.common.attachment.common.Parkourability;
import com.alrex.parcool.config.ParCoolConfig;
import java.nio.file.Files;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import strm.emfcompat.carryon.compat.CarryOnCompat;
import tschipp.carryon.common.carry.CarryOnData.CarryType;
import tschipp.carryon.common.carry.CarryOnDataManager;
import tschipp.carryon.common.carry.PickupHandler;
import tschipp.carryon.common.carry.PlacementHandler;

@Mod("carry_parkour_smoke")
public final class CarryParkourSmoke {
    private final boolean disabled = Boolean.getBoolean("carryParkourSmoke.disabled");
    private boolean loaded;
    private int step, timeout, settling, stops;

    public CarryParkourSmoke() {
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener((ParCoolActionEvent.StopEvent e) -> {
            if (e.getPlayer().isLocalPlayer() && e.getAction() instanceof Crawl) stops++;
        });
    }

    private void tick(ClientTickEvent.Post event) {
        try {
            var mc = Minecraft.getInstance();
            if (mc.getOverlay() != null || step == 6) return;
            require(++timeout < 2200, "timeout at step " + step);
            if (!loaded && mc.screen instanceof TitleScreen) {
                require(Files.exists(mc.gameDirectory.toPath().resolve(".carry-parkour-smoke")), "test instance");
                loaded = true;
                var settings = new LevelSettings("Carry Parkour", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                        true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("carry-" + System.nanoTime(), settings,
                        new WorldOptions(12345, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                                .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
                return;
            }
            LocalPlayer player = mc.player;
            if (player == null || mc.getSingleplayerServer() == null || player.tickCount < 20) return;
            Parkourability parkour = Parkourability.get(player);
            Crawl crawl = parkour.get(Crawl.class);
            var data = CarryOnDataManager.getCarryData(player);
            switch (step) {
                case 0 -> {
                    mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    ParCoolConfig.Client.getInstance().CrawlControl.set(Crawl.ControlType.Toggle);
                    crawl.toggleStatus = true;
                    step++;
                }
                case 1, 3 -> {
                    if (!crawl.isDoing() || data.isCarrying()) return;
                    verifyVeto(player, parkour, false);
                    boolean block = step == 1;
                    step++;
                    stops = 0;
                    server(mc, carrier -> pickup(carrier, block));
                }
                case 2, 4 -> {
                    boolean block = step == 2;
                    if (!data.isCarrying(block ? CarryType.BLOCK : CarryType.ENTITY) || ++settling < 5) return;
                    require(crawl.isDoing() == disabled, "active crawl with " + (block ? "block" : "entity"));
                    require(stops == (disabled ? 0 : 1), "native action stop event");
                    verifyVeto(player, parkour, !disabled);
                    require(CarryOnCompat.shouldRenderCarryPose(player) == !disabled, "EMF Compat carry pose during attempted crawl");
                    var animation = Animation.get(player);
                    animation.setAnimator(new CrawlAnimator());
                    require(animation.hasAnimator(), "test animator");
                    require(animation.shouldCancelAnimation(player) == !disabled, "pose arbitration");
                    require(animation.hasAnimator() == disabled, "residual animator cleared");
                    var charge = parkour.get(ChargeJump.class);
                    var chargeTick = ChargeJump.class.getDeclaredField("chargeTick");
                    chargeTick.setAccessible(true);
                    chargeTick.setInt(charge, 18);
                    var velocity = player.getDeltaMovement();
                    charge.onJump(player, parkour);
                    require(player.getDeltaMovement().equals(velocity) == !disabled, "charged jump impulse");
                    player.setDeltaMovement(velocity);
                    chargeTick.setInt(charge, 0);
                    settling = 0;
                    step++;
                    server(mc, carrier -> place(carrier, block));
                }
                case 5 -> {
                    if (data.isCarrying() || !crawl.isDoing()) return;
                    verifyVeto(player, parkour, false);
                    require(!Animation.get(player).shouldCancelAnimation(player), "animation after placement");
                    step++;
                    System.out.println("CARRY PARKOUR PASS " + (disabled ? "disabled" : "enabled"));
                    mc.stop();
                }
            }
        } catch (Throwable failure) { fail(failure); }
    }

    private static void verifyVeto(LocalPlayer player, Parkourability parkour, boolean expected) {
        for (var action : parkour.getList()) {
            require(NeoForge.EVENT_BUS.post(new ParCoolActionEvent.TryToStart(player, action)).isCanceled() == expected,
                    "start " + action.getClass().getSimpleName());
            require(NeoForge.EVENT_BUS.post(new ParCoolActionEvent.TryToContinue(player, action)).isCanceled() == expected,
                    "continue " + action.getClass().getSimpleName());
        }
    }

    private static void pickup(ServerPlayer carrier, boolean block) {
        var level = carrier.serverLevel();
        var pos = carrier.blockPosition().east(2);
        var data = CarryOnDataManager.getCarryData(carrier);
        data.setKeyPressed(true);
        if (block) {
            level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
            require(PickupHandler.tryPickUpBlock(carrier, pos, level, (state, at) -> true), "pick up chest");
            require(level.getBlockState(pos).isAir(), "chest removed from level");
        } else {
            var pig = EntityType.PIG.create(level);
            pig.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            level.addFreshEntity(pig);
            require(PickupHandler.tryPickupEntity(carrier, pig, entity -> true), "pick up pig");
        }
    }

    private static void place(ServerPlayer carrier, boolean block) {
        var floor = carrier.blockPosition().relative(block ? Direction.WEST : Direction.EAST, 2).below();
        if (block) {
            require(PlacementHandler.tryPlaceBlock(carrier, floor, Direction.UP, (pos, state) -> true), "place chest");
            require(carrier.serverLevel().getBlockState(floor.above()).is(Blocks.CHEST), "chest returned to level");
        } else {
            require(PlacementHandler.tryPlaceEntity(carrier, floor, Direction.UP, (pos, entity) -> true), "place pig");
        }
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> check) {
        var server = mc.getSingleplayerServer();
        var player = mc.player.getUUID();
        server.execute(() -> {
            try { check.accept(server.getPlayerList().getPlayer(player)); }
            catch (Throwable failure) { fail(failure); }
        });
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void fail(Throwable failure) {
        failure.printStackTrace();
        Runtime.getRuntime().halt(1);
    }
}
