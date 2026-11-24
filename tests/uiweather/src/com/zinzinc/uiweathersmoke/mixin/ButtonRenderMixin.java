// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.uiweathersmoke.mixin;
import com.zinzinc.uiweathersmoke.Entrypoint;
import com.zinzinc.uiweathersmoke.UiChecks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(AbstractButton.class)
public abstract class ButtonRenderMixin {
    @Inject(method = "renderWidget", at = @At("HEAD"))
    private void compat$render(GuiGraphics graphics, int x, int y, float tick, CallbackInfo ci) {
        if (Entrypoint.MODE.equals("ui")) UiChecks.rendered(this);
    }
}
