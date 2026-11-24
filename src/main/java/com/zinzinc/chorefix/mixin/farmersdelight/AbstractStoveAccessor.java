// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.farmersdelight;

import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "vectorwing.farmersdelight.common.block.entity.AbstractStoveBlockEntity", remap = false)
public interface AbstractStoveAccessor {
    @Accessor("items") ItemStackHandler zinzincfix$getItems();
    @Accessor("cookingProgress") int[] zinzincfix$getCookingProgress();
    @Accessor("cookingTime") int[] zinzincfix$getCookingTime();
    @Accessor("quickRecipeLookup") RecipeManager.CachedCheck<?, ?> zinzincfix$getQuickRecipeLookup();
}
