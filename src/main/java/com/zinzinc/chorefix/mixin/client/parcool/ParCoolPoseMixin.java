// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.parcool;

import com.zinzinc.chorefix.ZinZincFix;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Pseudo
@Mixin(targets = "strm.emfcompat.parcool.compat.ParCoolPose", remap = false)
abstract class ParCoolPoseMixin {
    @Shadow @Final public static Set<?> WHOLE_MODEL;
    @Unique private static final AnimatorAccess ZINZINCFIX_ANIMATOR = AnimatorAccess.find();

    @ModifyArgs(method = "captureRotations", at = @At(value = "INVOKE",
            target = "Lstrm/emfcompat/parcool/compat/ParCoolPose;capture(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/client/model/PlayerModel;Ljava/util/Set;Lstrm/emfcompat/parcool/compat/ParCoolPose$Target;FZ)V"))
    private static void zinzincfix$keepGroundPosePivots(Args args) {
        if (ZINZINCFIX_ANIMATOR != null && ZINZINCFIX_ANIMATOR.usesGroundPose(args.get(0))) {
            // The limb pivots are relative to ParCool's own torso pose.
            args.set(2, WHOLE_MODEL);
            args.set(5, false);
        }
    }

    private record AnimatorAccess(Method getAnimation, Field animator, Class<?> crawl, Class<?> slide) {
        private static AnimatorAccess find() {
            try {
                var animation = Class.forName("com.alrex.parcool.common.attachment.client.Animation");
                var animator = animation.getDeclaredField("animator");
                animator.setAccessible(true);
                return new AnimatorAccess(animation.getMethod("get", Player.class), animator,
                        Class.forName("com.alrex.parcool.client.animation.impl.CrawlAnimator"),
                        Class.forName("com.alrex.parcool.client.animation.impl.SlidingAnimator"));
            } catch (ReflectiveOperationException | LinkageError failure) {
                ZinZincFix.LOGGER.warn("Could not resolve ParCool's ground animators", failure);
                return null;
            }
        }

        private boolean usesGroundPose(Player player) {
            try {
                var animation = getAnimation.invoke(null, player);
                var active = animation == null ? null : animator.get(animation);
                return crawl.isInstance(active) || slide.isInstance(active);
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException("Could not read ParCool's active animator", failure);
            }
        }
    }
}
