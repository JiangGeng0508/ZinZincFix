// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.createfood;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CakeBlock;
import net.neoforged.neoforge.common.Tags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "dev.averageanime.block.type.display.BlockFoodConversion", remap = false)
abstract class BlockFoodConversionMixin {
    // This stack is the clicked block's item. Create Food already skips its
    // dedicated display blocks here; those have their own interaction handlers.
    @WrapOperation(method = "tryTransform", at = @At(value = "INVOKE", target =
            "Ldev/averageanime/config/ConfigValues;isDisplayInteractionExcluded(Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean zinzincfix$excludeNonFoodBlocks(ItemStack stack, Operation<Boolean> excluded) {
        var block = Block.byItem(stack.getItem());
        boolean food = stack.has(DataComponents.FOOD) || stack.is(Tags.Items.FOODS) || block instanceof CakeBlock
                || FoodRegistryAccessor.zinzincfix$isRegistered(stack.getItem())
                || FoodRegistryAccessor.zinzincfix$isCompatBlock(block);
        return !food || excluded.call(stack);
    }
}
