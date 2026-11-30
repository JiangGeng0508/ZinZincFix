// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zinzinc.chorefix.ZinZincFix;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

public final class ParCoolSideRollCamera {
    private static final BodyPose BODY_POSE = BodyPose.find();

    private ParCoolSideRollCamera() {}

    public static Quaternionf captureInverseStart(Object animator, Player player, Object parkourability) {
        if (BODY_POSE == null) return null;
        try {
            Object start = BODY_POSE.animator().newInstance(BODY_POSE.direction().get(animator));
            return BODY_POSE.rotation(start, player, parkourability, 0, 0).conjugate();
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not sample the initial ParCool side-roll pose", failure);
        }
    }

    public static void apply(ViewportEvent.ComputeCameraAngles event, Object animator, Player player,
            Object parkourability, Quaternionf inverseStart) {
        float partialTick = (float) event.getPartialTick();
        float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
        Quaternionf bodyRotation;
        try {
            bodyRotation = BODY_POSE.rotation(animator, player, parkourability, partialTick, bodyYaw);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not sample the ParCool side-roll pose", failure);
        }
        Quaternionf bodyBasis = new Quaternionf().rotationY((180 - bodyYaw) * Mth.DEG_TO_RAD);
        Quaternionf view = new Quaternionf().rotationYXZ((180 - event.getYaw()) * Mth.DEG_TO_RAD,
                -event.getPitch() * Mth.DEG_TO_RAD, -event.getRoll() * Mth.DEG_TO_RAD);
        // Apply the body rotation relative to its resting pose in world coordinates.
        Quaternionf rotation = bodyRotation.mul(inverseStart).conjugateBy(bodyBasis).mul(view).normalize();
        setCameraAngles(event, rotation);
    }

    private static void setCameraAngles(ViewportEvent.ComputeCameraAngles event, Quaternionf rotation) {
        Matrix3f basis = rotation.get(new Matrix3f());
        double horizontal = Math.hypot(basis.m20(), basis.m22());
        double yaw;
        double roll;
        if (horizontal < 1e-5) {
            // Looking straight up or down, yaw and roll share an axis.
            yaw = Math.atan2(-basis.m02(), basis.m00());
            roll = 0;
        } else {
            yaw = Math.atan2(basis.m20(), basis.m22());
            roll = Math.atan2(basis.m01(), basis.m11());
        }
        float eventYaw = 180 - (float) Math.toDegrees(yaw);
        event.setYaw(event.getYaw() + Mth.wrapDegrees(eventYaw - event.getYaw()));
        event.setPitch((float) -Math.toDegrees(Math.atan2(-basis.m21(), horizontal)));
        event.setRoll((float) -Math.toDegrees(roll));
    }

    private record BodyPose(Constructor<?> animator, Field direction, Constructor<?> rotator, Method rotate) {
        private static BodyPose find() {
            try {
                Class<?> animator = Class.forName("com.alrex.parcool.client.animation.impl.RollAnimator");
                Field direction = animator.getDeclaredField("direction");
                direction.setAccessible(true);
                Class<?> rotator = Class.forName("com.alrex.parcool.client.animation.PlayerModelRotator");
                Class<?> parkourability = Class.forName("com.alrex.parcool.common.attachment.common.Parkourability");
                return new BodyPose(animator.getConstructor(direction.getType()), direction,
                        rotator.getConstructor(PoseStack.class, Player.class, float.class, float.class),
                        animator.getMethod("rotatePost", Player.class, parkourability, rotator));
            } catch (ReflectiveOperationException | LinkageError failure) {
                ZinZincFix.LOGGER.warn("Could not find ParCool's side-roll body rotation", failure);
                return null;
            }
        }

        private Quaternionf rotation(Object animator, Player player, Object parkourability, float partialTick,
                float bodyYaw) throws ReflectiveOperationException {
            var stack = new PoseStack();
            rotate.invoke(animator, player, parkourability, rotator.newInstance(stack, player, partialTick, bodyYaw));
            return new Quaternionf().setFromNormalized(stack.last().pose());
        }
    }
}
