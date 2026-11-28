// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.handsonsmoke;

import com.mojang.authlib.GameProfile;
import com.pockyl.diegesis.api.state.StationState;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationType;
import com.pockyl.handson_delight.station.BoardLogic;
import com.pockyl.handson_delight.station.CuttingBoardStation;
import com.pockyl.handson_delight.station.KitchenBoard;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("hands_on_smoke")
public final class CuttingSmoke {
    private int ticks;
    private boolean finished;

    public CuttingSmoke() {
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private void tick(ServerTickEvent.Post event) {
        if (finished || ++ticks < 10) return;
        finished = true;
        try {
            var level = event.getServer().overworld();
            var pos = level.getSharedSpawnPos().above(3);
            int batch = Integer.getInteger("handsOnSmoke.expectedBatch", 1);
            checkCut(level, pos, 16, batch);
            checkCut(level, pos.east(), 1, 1);
            System.out.println("HANDS-ON CUTTING PASS batch=" + batch);
            event.getServer().halt(false);
        } catch (Throwable failure) {
            failure.printStackTrace();
            Runtime.getRuntime().halt(1);
        }
    }

    private static void checkCut(ServerLevel level, BlockPos pos, int cabbage, int expected) {
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("farmersdelight:cutting_board"));
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        var board = KitchenBoard.of(level.getBlockEntity(pos));
        var cook = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "CuttingProbe"));
        cook.setGameMode(GameType.SURVIVAL);
        cook.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
        var knife = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("farmersdelight:iron_knife")));
        cook.inventoryMenu.setCarried(knife);
        board.handson$store(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("farmersdelight:cabbage")), cabbage));
        var station = new BoardContext(level, pos, cook, new StationState(CuttingBoardStation.SCHEMA), new CompoundTag());
        var logic = new BoardLogic(station);
        var action = new CompoundTag();
        action.putInt("mark", 0);
        action.putFloat("at", 10);
        logic.onCustomAction(station, cook, CuttingBoardStation.ACTION_CHOP, action);

        int leaves = cook.getInventory().countItem(BuiltInRegistries.ITEM.get(ResourceLocation.parse("farmersdelight:cabbage_leaf")));
        require(board.handson$stored().getCount() == cabbage - expected, "remaining cabbage");
        require(leaves == expected * 2, "recipe outputs: " + leaves);
        require(knife.getDamageValue() == expected, "knife damage: " + knife.getDamageValue());
        require(station.cut().getInt(CuttingBoardStation.COUNT) == expected, "reported number of cuts");
    }

    private static void require(boolean value, String check) {
        if (!value) throw new AssertionError(check);
    }

    private record BoardContext(ServerLevel level, BlockPos pos, Player cook, StationState state, CompoundTag cut)
            implements StationContext {
        @Override public StationType type() { return CuttingBoardStation.TYPE; }
        @Override public BlockState blockState() { return level.getBlockState(pos); }
        @Override public Direction facing() { return Direction.NORTH; }
        @Override public Collection<? extends Player> users() { return List.of(cook); }
        @Override public void effect(ResourceLocation key, String target, CompoundTag data) {
            if (key.equals(CuttingBoardStation.EFFECT_CHOPPED)) cut.merge(data);
        }
    }
}
