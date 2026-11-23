package com.zinzinc.chorefix.mixin.client.oreganized;

import com.zinzinc.chorefix.compat.OreganizedAnimationCompat;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "strm.touchnmotion.TouchNMotionHook", remap = false)
public abstract class TouchNMotionHookMixin {
    @Inject(method = "applyAll", at = @At("TAIL"))
    private static void zinzincfix$restorePushingArms(UUID uuid, Function<String, ModelPart> parts,
            boolean player, boolean mainModel, CallbackInfo ci) {
        // Apply after the EMF/TNM pass, before TNM copies the pose to sleeves and armour.
        if (player) OreganizedAnimationCompat.applyPushingArms(uuid, parts);
    }
}
