// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.worldplaytime;

import com.zinzinc.chorefix.client.playtime.InstancePlayTime;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SelectWorldScreen.class)
abstract class SelectWorldScreenMixin extends Screen {
    protected SelectWorldScreenMixin(Component title) {
        super(title);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/GuiGraphics;drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"), index = 3)
    private int zinzincfix$titleY(int y) {
        return y - 7;
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void zinzincfix$showTotal(CallbackInfo ci) {
        addRenderableWidget(new StringWidget(0, 11, width, 9, InstancePlayTime.label(), font)
                .setColor(0xffcccccc));
    }
}
