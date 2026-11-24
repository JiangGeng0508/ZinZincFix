// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.animationsmoke;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;

/** Captures the real EMF/FA Player render path after the numerical checks. */
public final class LeadVisualChecks {
    private static RemotePlayer actor;
    private static BlockPos leverPos;
    private static BlockState lever;
    private static AttachmentType<Long> pushTime;
    private static int frames;
    private static final AtomicInteger saved = new AtomicInteger();

    static boolean frame() throws Exception {
        Minecraft mc = Minecraft.getInstance();
        if (actor == null) {
            mc.setScreen(null);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            leverPos = mc.player.blockPosition().offset(8, 1, 0);
            var block = BuiltInRegistries.BLOCK.stream().filter(candidate -> candidate.getClass().getName()
                    .equals("galena.oreganized.plumbum.world.block.SturdyLeverBlock")).findFirst().orElseThrow();
            lever = block.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL)
                    .setValue(LeverBlock.FACING, Direction.NORTH).setValue(LeverBlock.POWERED, false);
            mc.getSingleplayerServer().execute(() -> {
                var level = mc.getSingleplayerServer().overworld();
                level.setBlock(leverPos.south(), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(leverPos, lever, 3);
                level.setDayTime(6000);
            });
            actor = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "LeadVisual"));
            actor.setId(987654321);
            actor.setPos(leverPos.getX() + 0.25, leverPos.getY() - 1, leverPos.getZ() - 0.4);
            actor.xo = actor.getX(); actor.yo = actor.getY(); actor.zo = actor.getZ();
            actor.xOld = actor.getX(); actor.yOld = actor.getY(); actor.zOld = actor.getZ();
            actor.setOnGround(true);
            mc.level.addEntity(actor);
            mc.player.setPos(leverPos.getX() - 2.0, leverPos.getY() - 1, leverPos.getZ() - 2);
            aim(mc.player, actor.position().add(0, 1.3, 0.4));
            Object holder = Class.forName("galena.oreganized.plumbum.index.PlumbumAttachmentTypes").getField("LAST_PUSH_TIME").get(null);
            @SuppressWarnings("unchecked")
            AttachmentType<Long> attachment = (AttachmentType<Long>) holder.getClass().getMethod("get").invoke(holder);
            pushTime = attachment;
        }
        frames++;
        actor.setOnGround(true);
        Vec3 point = mc.level.getBlockState(leverPos).getShape(mc.level, leverPos).isEmpty() ? Vec3.atCenterOf(leverPos)
                : mc.level.getBlockState(leverPos).getShape(mc.level, leverPos).bounds().getCenter()
                    .add(leverPos.getX(), leverPos.getY(), leverPos.getZ());
        if (frames < 250) aim(actor, point);
        else { actor.setYRot(180); actor.yHeadRot = 180; actor.yBodyRot = 180; actor.setXRot(0); }
        if (frames >= 180 && frames < 250) actor.setData(pushTime, mc.level.getGameTime());
        if (frames == 90) capture("lead-idle-off.png");
        if (frames == 100) mc.getSingleplayerServer().execute(() ->
                mc.getSingleplayerServer().overworld().setBlock(leverPos, lever.setValue(LeverBlock.POWERED, true), 3));
        if (frames == 170) capture("lead-idle-on.png");
        if (frames == 172) {
            mc.player.setPos(leverPos.getX() - 1.4, leverPos.getY() - 1, leverPos.getZ() + 0.5);
            aim(mc.player, actor.position().add(0, 1.3, 0.1));
        }
        if (frames == 179) capture("lead-idle-front.png");
        if (frames == 240) capture("lead-pushing.png");
        if (frames == 320) capture("lead-released.png");
        if (frames >= 340 && saved.get() == 5) return true;
        return false;
    }

    private static void aim(net.minecraft.world.entity.LivingEntity player, Vec3 point) {
        Vec3 delta = point.subtract(player.getEyePosition());
        float yaw = (float)Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float pitch = (float)-Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance()));
        player.setYRot(yaw); player.yRotO = yaw; player.yHeadRot = yaw; player.yHeadRotO = yaw;
        player.yBodyRot = yaw; player.yBodyRotO = yaw;
        player.setXRot(pitch); player.xRotO = pitch;
    }

    private static void capture(String name) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        Class<?> runtime = Class.forName("strm.touchnmotion.interaction.InteractionRuntime");
        Class<?> effector = Class.forName("strm.touchnmotion.interaction.Effector");
        var weight = runtime.getMethod("weight", UUID.class, effector, String.class);
        Object right = effector.getField("RIGHT_ARM").get(null), left = effector.getField("LEFT_ARM").get(null);
        var poses = Class.forName("strm.touchnmotion.TouchNMotionHook$Posed").getDeclaredField("BY_PLAYER");
        poses.setAccessible(true);
        float[] pose = (float[]) ((Map<?, ?>) poses.get(null)).get(actor.getUUID());
        var states = Class.forName("strm.touchnmotion.buttonpress.ButtonPress").getDeclaredField("STATES");
        states.setAccessible(true);
        Object state = states.getType().getMethod("fresh", UUID.class).invoke(states.get(null), actor.getUUID());
        boolean bodySupport = false;
        if (state != null) {
            var support = state.getClass().getDeclaredField("lowReach"); support.setAccessible(true);
            bodySupport = (boolean) support.getType().getMethod("active").invoke(support.get(state));
        }
        if (name.equals("lead-idle-on.png") && !bodySupport) {
            throw new AssertionError("Real rendered lead contact lost native reaching body support");
        }
        System.out.println("LEAD VISUAL STATE: " + name + " R=" + weight.invoke(null, actor.getUUID(), right, "ButtonPress")
                + " L=" + weight.invoke(null, actor.getUUID(), left, "ButtonPress")
                + " bodySupport=" + bodySupport
                + " rotations=" + (pose == null ? "missing" : pose[15] + "," + pose[16] + ";" + pose[21] + "," + pose[22]));
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), message -> saved.incrementAndGet());
        System.out.println("LEAD VISUAL CAPTURE: " + name);
    }
}
