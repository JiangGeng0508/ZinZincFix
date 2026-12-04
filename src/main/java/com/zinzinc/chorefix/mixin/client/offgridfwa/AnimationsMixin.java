// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgridfwa;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.zinzinc.chorefix.client.OffgridFwaCompat;
import fr.madu59.fwa.Animations;
import java.util.concurrent.ConcurrentHashMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "fr.madu59.fwa.Animations", remap = false)
public abstract class AnimationsMixin {
    @ModifyExpressionValue(method = {"hasSection", "removeAt", "removeChunk", "containsAt", "getAt", "add", "isEmpty", "clear", "entrySet", "values", "clearModelCache"},
            at = @At(value = "FIELD", target = "Lfr/madu59/fwa/Animations;perSectionMap:Ljava/util/concurrent/ConcurrentHashMap;", opcode = 180))
    private ConcurrentHashMap<Long, Animations.Bucket> zinzincfix$layerStorage(ConcurrentHashMap<Long, Animations.Bucket> original) {
        return OffgridFwaCompat.storage(original);
    }

    @Inject(method = "clearModelCache", at = @At("TAIL"))
    private void zinzincfix$reloadLayerModels(CallbackInfo ci) {
        if (OffgridFwaCompat.current() == null) OffgridFwaCompat.clearModels();
    }
}
