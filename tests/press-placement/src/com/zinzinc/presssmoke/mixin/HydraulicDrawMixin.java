// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.presssmoke.mixin;

import com.zinzinc.presssmoke.PressSmoke;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.lopyluna.dndesires.compat.jei.category.HydraulicCategory", remap = false)
abstract class HydraulicDrawMixin {
    @Inject(method = "draw(Lcom/simibubi/create/content/processing/basin/BasinRecipe;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/client/gui/GuiGraphics;DD)V",
            at = @At("RETURN"))
    private void pressSmoke$rendered(@Coerce Object recipe, IRecipeSlotsView slots, GuiGraphics graphics,
                                     double mouseX, double mouseY, CallbackInfo callback) {
        PressSmoke.lastDrawn = recipe;
    }
}
