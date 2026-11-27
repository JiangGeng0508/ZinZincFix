// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.createfood;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "dev.averageanime.block.type.display.FoodBlock$Registry", remap = false)
public interface FoodRegistryAccessor {
    @Invoker("isRegistered")
    static boolean zinzincfix$isRegistered(Item item) { throw new AssertionError(); }

    @Invoker("isCompatBlock")
    static boolean zinzincfix$isCompatBlock(Block block) { throw new AssertionError(); }
}
