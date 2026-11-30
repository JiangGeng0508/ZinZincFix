// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.animationsmoke;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix3f;
import org.joml.Vector3f;

final class ParCoolRollChecks {
    private ParCoolRollChecks() {}

    static void run(Minecraft mc, boolean patched) throws Exception {
        LocalPlayer player = mc.player;
        Class<?> animationClass = Class.forName("com.alrex.parcool.common.attachment.client.Animation");
        Object animation = animationClass.getMethod("get", Player.class).invoke(null, player);
        var animatorField = animationClass.getDeclaredField("animator");
        animatorField.setAccessible(true);
        Class<?> parkourClass = Class.forName("com.alrex.parcool.common.attachment.common.Parkourability");
        Object parkour = parkourClass.getMethod("get", Player.class).invoke(null, player);
        Class<?> rollClass = Class.forName("com.alrex.parcool.common.action.impl.Roll");
        Object roll = parkourClass.getMethod("get", Class.class).invoke(parkour, rollClass);
        var start = rollClass.getMethod("start", Player.class, parkourClass, ByteBuffer.class);
        var tick = rollClass.getMethod("tick");
        var finish = rollClass.getMethod("finish", Player.class);
        int duration = (int) rollClass.getMethod("getRollMaxTick").invoke(roll);
        Class<?> direction = Class.forName("com.alrex.parcool.common.action.impl.Roll$Direction");
        Class<?> rotator = Class.forName("com.alrex.parcool.client.animation.PlayerModelRotator");
        var makeRotator = rotator.getConstructor(PoseStack.class, Player.class, float.class, float.class);
        var cameraSetup = animationClass.getMethod("cameraSetup", ViewportEvent.ComputeCameraAngles.class,
                LocalPlayer.class, parkourClass);
        Class<?> settings = Class.forName("com.alrex.parcool.config.ParCoolConfig$Client$Booleans");
        Object cameraSetting = settings.getField("EnableCameraAnimationOfRolling").get(null);
        var setSetting = settings.getMethod("set", Boolean.class);
        Object originalSetting = settings.getMethod("get").invoke(cameraSetting);
        CameraType view = mc.options.getCameraType();
        var velocity = player.getDeltaMovement();
        int samples = 0;
        try {
            setSetting.invoke(cameraSetting, true);
            for (String side : new String[] {"Left", "Right"}) {
                int ordinal = ((Enum<?>) direction.getField(side).get(null)).ordinal();
                start.invoke(roll, player, parkour, ByteBuffer.allocate(4).putInt(0, ordinal));
                Object animator = animatorField.get(animation);
                var advanceAnimator = animator.getClass().getMethod("tick", Player.class);
                var rotateBody = animator.getClass().getMethod("rotatePost", Player.class, parkourClass, rotator);
                var resting = new PoseStack();
                rotateBody.invoke(animator, player, parkour, makeRotator.newInstance(resting, player, 0F, 0F));
                Matrix3f inverseRest = new Matrix3f(resting.last().pose()).transpose();
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                boolean changedAim = false;
                for (int frame = 0; frame <= 2 * duration; frame++) {
                    float partial = frame % 2 * 0.5F;
                    float yaw = 171 + 2 * frame;
                    float pitch = frame == 0 ? 90F : frame % 3 == 0 ? 89.9F : 31F;
                    float rollAngle = 7F;
                    var base = orientation(yaw, pitch, rollAngle);
                    var event = new ViewportEvent.ComputeCameraAngles(new Camera(), partial, yaw, pitch, rollAngle);
                    cameraSetup.invoke(animation, event, player, parkour);
                    var actual = orientation(event.getYaw(), event.getPitch(), event.getRoll());

                    float bodyYaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
                    var body = new PoseStack();
                    body.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw));
                    rotateBody.invoke(animator, player, parkour, makeRotator.newInstance(body, player, partial, bodyYaw));
                    Matrix3f expected = new Matrix3f(body.last().pose()).mul(inverseRest)
                            .rotateY((bodyYaw - 180) * Mth.DEG_TO_RAD).mul(base);
                    if (patched) {
                        Matrix3f expectedCamera = frame == 2 * duration ? base : expected;
                        require(actual.equals(expectedCamera, 0.0002F), side + " camera follows body at sample " + frame);
                    } else {
                        require(actual.getColumn(2, new Vector3f()).distance(base.getColumn(2, new Vector3f())) < 0.0002F,
                                side + " native roll only spins around the viewing axis at sample " + frame);
                    }
                    changedAim |= actual.getColumn(2, new Vector3f()).distance(base.getColumn(2, new Vector3f())) > 0.2F;
                    if (frame == 0 || frame == 2 * duration) {
                        require(actual.equals(base, 0.0002F), side + " camera is at rest at sample " + frame);
                    }
                    if (frame == duration) {
                        setSetting.invoke(cameraSetting, false);
                        checkGatedCamera(cameraSetup, animation, player, parkour);
                        setSetting.invoke(cameraSetting, true);
                        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                        checkGatedCamera(cameraSetup, animation, player, parkour);
                        mc.options.setCameraType(CameraType.FIRST_PERSON);
                    }
                    if (partial > 0) {
                        advanceAnimator.invoke(animator, player);
                        tick.invoke(roll);
                    }
                    samples++;
                }
                require(changedAim == patched, side + " camera changes aim only when following the body");
                finish.invoke(roll, player);
                tick.invoke(roll);
            }
        } finally {
            animationClass.getMethod("removeAnimator").invoke(animation);
            player.setDeltaMovement(velocity);
            mc.options.setCameraType(view);
            setSetting.invoke(cameraSetting, originalSetting);
        }
        System.out.println("PARCOOL ROLL CAMERA PASS: " + samples + " left/right samples and camera option checks");
    }

    private static void checkGatedCamera(Method cameraSetup, Object animation, Player player,
            Object parkour) throws ReflectiveOperationException {
        var event = new ViewportEvent.ComputeCameraAngles(new Camera(), 0.5, 120, 30, 7);
        cameraSetup.invoke(animation, event, player, parkour);
        require(event.getYaw() == 120 && event.getPitch() == 30 && event.getRoll() == 7,
                "ParCool's camera option and camera perspective control side-roll rotation");
    }

    private static Matrix3f orientation(float yaw, float pitch, float roll) {
        return new Matrix3f().rotationYXZ((180 - yaw) * Mth.DEG_TO_RAD, -pitch * Mth.DEG_TO_RAD, -roll * Mth.DEG_TO_RAD);
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
