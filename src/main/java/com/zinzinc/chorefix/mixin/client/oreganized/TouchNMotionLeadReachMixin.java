// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.oreganized;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.zinzinc.chorefix.client.TouchNMotionLeadCompat;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "strm.touchnmotion.buttonpress.ButtonPress", remap = false)
public abstract class TouchNMotionLeadReachMixin {
    @WrapOperation(method = "reachContact", at = @At(value = "INVOKE",
            target = "Lstrm/touchnmotion/interaction/InteractionRuntime;weight(Ljava/util/UUID;Lstrm/touchnmotion/interaction/Effector;)F"))
    private static float zinzincfix$ownSecondHand(UUID uuid, @Coerce Object hand, Operation<Float> original) {
        // The second hand of this same contact must not count as a conflicting pose.
        return TouchNMotionLeadCompat.ownsLeadHand(uuid, hand) ? 0.0F : original.call(uuid, hand);
    }

    @WrapOperation(method = "reachContact", at = @At(value = "INVOKE",
            target = "Lstrm/touchnmotion/torso/LowReach;apply(Ljava/util/function/Function;ZLorg/joml/Vector3f;FLstrm/touchnmotion/torso/LowReach$State;)V"))
    private static void zinzincfix$fitBothShoulders(Function<String, ModelPart> parts, boolean right,
            Vector3f target, float weight, @Coerce Object state, Operation<Void> original,
            @Local(argsOnly = true) UUID uuid) {
        if (!TouchNMotionLeadCompat.reachBoth(uuid, parts, right, target, weight, state)) {
            original.call(parts, right, target, weight, state);
        }
    }
}
