// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.animationsmoke;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Uses the actual passive provider, arbiter, hand stage and Oreganized model injections. */
public final class LeadContactChecks {
    private static final boolean PATCHED = !Boolean.getBoolean("animationSmoke.baseline");
    private static int checks;
    private static BlockPos targetPos;
    private static final Class<?> FRAME = type("strm.emfcompat.core.ik.IKFrame");
    private static final Class<?> CONTEXT = type("strm.touchnmotion.interaction.InteractionContext");
    private static final Class<?> CANDIDATE = type("strm.touchnmotion.interaction.Candidate");
    private static final Class<?> EFFECTOR = type("strm.touchnmotion.interaction.Effector");

    static void run() throws Exception {
        Minecraft mc = Minecraft.getInstance();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        Block leadLever = find("SturdyLeverBlock");
        Block leadDoor = find("LeadDoorBlock");
        BlockPos pos = mc.player.blockPosition().offset(12, 1, 0);
        targetPos = pos;
        // Isolate the target from the earlier pressure tests and use the same
        // geometry for original and lead levers, without any use/push state.
        mc.level.setBlock(pos.south(), Blocks.STONE.defaultBlockState(), 2);
        BlockState lever = leadLever.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL)
                .setValue(LeverBlock.FACING, Direction.NORTH).setValue(LeverBlock.POWERED, false);
        for (double side : new double[] {-0.3, 0.3}) {
            RemotePlayer player = player(pos, side);
            mc.level.setBlock(pos, lever, 2);
            List<Object> idle = collect("buttonpress.ButtonPress", player);
            check(arms(idle) == (PATCHED ? 2 : 1), "passive lead lever contact has expected hands on side " + side);
            float[] shut = angles(idle);
            mc.level.setBlock(pos, lever.setValue(LeverBlock.POWERED, true), 2);
            List<Object> powered = collect("buttonpress.ButtonPress", player);
            check(arms(powered) == (PATCHED ? 2 : 1), "both contacts survive lever power change");
            check(distance(shut, angles(powered)) > 0.01F, "contact follows lever state rather than a constant pose");
            check("HAND".equals(CANDIDATE.getMethod("swing").invoke(powered.get(0)).toString()), "native swing handling retained");
            check(!armsClaimed(player), "idle contact does not reserve arms against TNM");
            // Both contacts obey TNM's arbiter independently, so a taken hand
            // never suppresses the other native contact.
            Object right = EFFECTOR.getField("RIGHT_ARM").get(null);
            @SuppressWarnings("unchecked")
            Map<Object, Object> resolved = (Map<Object, Object>) type("strm.touchnmotion.interaction.Arbiter")
                    .getMethod("resolve", List.class, Set.class, Map.class).invoke(null, powered, Set.of(right), Map.of());
            if (PATCHED) check(resolved.size() == 1 && !resolved.containsKey(right), "occupied hand yields while free contact remains");
            mc.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            mc.level.setBlock(pos, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL)
                    .setValue(LeverBlock.FACING, Direction.NORTH), 2);
            check(arms(collect("buttonpress.ButtonPress", player)) == 1, "vanilla lever keeps nearest single hand");
            mc.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            mc.level.setBlock(pos, lever, 2);
            verifyRuntime(player, pos, lever);
            player.discard();
        }
        mc.level.setBlock(pos.south(), Blocks.AIR.defaultBlockState(), 2);
        BlockState door = leadDoor.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        BlockPos doorPos = pos.below();
        mc.level.setBlock(doorPos, door, 2);
        mc.level.setBlock(doorPos.above(), door.setValue(DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2);
        RemotePlayer player = player(pos, -0.3);
        player.setPos(player.getX(), player.getY(), pos.getZ() + 0.1);
        player.xo = player.getX(); player.yo = player.getY(); player.zo = player.getZ();
        targetPos = doorPos;
        List<Object> heldDoor = collect("doorhold.DoorHold", player);
        check(arms(heldDoor) == (PATCHED ? 2 : 0), "passive lead door uses native handle contact");
        mc.level.setBlock(doorPos, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST), 2);
        check(arms(collect("doorhold.DoorHold", player)) == 1, "vanilla door remains native single hand");
        mc.level.setBlock(doorPos, Blocks.AIR.defaultBlockState(), 2);
        mc.level.setBlock(doorPos.above(), Blocks.AIR.defaultBlockState(), 2);
        check(collect("buttonpress.ButtonPress", player).isEmpty(), "no target does not invent an active pose");
        verifyNativePushing(player);
        player.discard();
        System.out.println("LEAD CONTACT " + (PATCHED ? "PATCHED" : "BASELINE") + " PASS: " + checks + " checks");
    }

    private static List<Object> collect(String name, AbstractClientPlayer player) throws Exception {
        Class<?> providerType = type("strm.touchnmotion." + name);
        if (name.equals("buttonpress.ButtonPress")) lookAt(player);
        Object provider = providerType.getField("INSTANCE").get(null);
        Constructor<?> constructor = CONTEXT.getDeclaredConstructor(AbstractClientPlayer.class, FRAME,
                long.class, double.class, Map.class, Map.class);
        constructor.setAccessible(true);
        Map<String, String> decisions = new HashMap<>();
        Object context = constructor.newInstance(player, frame(player), System.nanoTime(), 0.05, new HashMap<>(), decisions);
        Method enter = CONTEXT.getDeclaredMethod("enter", String.class); enter.setAccessible(true);
        enter.invoke(context, providerType.getMethod("id").invoke(provider));
        List<Object> candidates = new ArrayList<>();
        providerType.getMethod("collect", CONTEXT, List.class).invoke(provider, context, candidates);
        return candidates;
    }

    private static void verifyRuntime(RemotePlayer player, BlockPos pos, BlockState lever) throws Exception {
        Class<?> runtime = type("strm.touchnmotion.interaction.InteractionRuntime");
        Method modelPose = runtime.getMethod("modelPose", AbstractClientPlayer.class, FRAME);
        Method begin = runtime.getMethod("beginHands", UUID.class, Function.class);
        Method apply = runtime.getMethod("apply", UUID.class, Function.class);
        Method aim = type("strm.touchnmotion.buttonpress.ButtonPress").getMethod("aimArm", UUID.class, Function.class, Map.class);
        Method reach = type("strm.touchnmotion.buttonpress.ButtonPress").getMethod("reachContact", UUID.class, Function.class);
        Method contacts = type("strm.touchnmotion.interaction.HandContacts").getMethod("apply", UUID.class, Function.class, Map.class, boolean.class);
        Method finish = runtime.getMethod("finishHands", UUID.class, Function.class, Map.class, float.class, boolean.class);
        Object right = EFFECTOR.getField("RIGHT_ARM").get(null), left = EFFECTOR.getField("LEFT_ARM").get(null);
        Method weight = runtime.getMethod("weight", UUID.class, EFFECTOR, String.class);
        HumanoidModel<RemotePlayer> model = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER));
        Function<String, ModelPart> parts = name -> switch (name) {
            case "right_arm" -> model.rightArm;
            case "left_arm" -> model.leftArm;
            case "body" -> model.body;
            case "head" -> model.head;
            case "right_leg" -> model.rightLeg;
            case "left_leg" -> model.leftLeg;
            default -> null;
        };
        float[] before = null, after = null;
        for (int i = 0; i < 60; i++) {
            if (i == 30) Minecraft.getInstance().level.setBlock(pos, lever.setValue(LeverBlock.POWERED, true), 2);
            lookAt(player);
            modelPose.invoke(null, player, frame(player));
            for (var part : List.of(model.rightArm, model.leftArm, model.body, model.head, model.rightLeg, model.leftLeg)) part.resetPose();
            reach.invoke(null, player.getUUID(), parts);
            Object base = begin.invoke(null, player.getUUID(), parts);
            apply.invoke(null, player.getUUID(), parts);
            aim.invoke(null, player.getUUID(), parts, base);
            contacts.invoke(null, player.getUUID(), parts, base, true);
            finish.invoke(null, player.getUUID(), parts, base, (float)i, true);
            if (i == 29) before = new float[] {model.rightArm.xRot, model.rightArm.yRot, model.leftArm.xRot, model.leftArm.yRot};
            if (i == 59) after = new float[] {model.rightArm.xRot, model.rightArm.yRot, model.leftArm.xRot, model.leftArm.yRot};
            Thread.sleep(8); // Let the native wall-clock fades advance; no test rewrites its slots.
        }
        float rw = (float) weight.invoke(null, player.getUUID(), right, "ButtonPress");
        float lw = (float) weight.invoke(null, player.getUUID(), left, "ButtonPress");
        check((rw > 0.5F && lw > 0.5F) == PATCHED, "native runtime owns both lead contacts only with patch");
        check(distance(before, after) > 0.02F, "rendered native hand stage follows changing lever");
        Minecraft.getInstance().level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        Minecraft.getInstance().level.setBlock(pos, Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.NORTH), 2);
        lookAt(player);
        modelPose.invoke(null, player, frame(player));
        Map<?, ?> remembered = (Map<?, ?>) type("strm.touchnmotion.interaction.HandContacts")
                .getMethod("snapshot", UUID.class).invoke(null, player.getUUID());
        check(remembered.keySet().stream().noneMatch(key -> key.toString().startsWith("ButtonPress:")),
                "switching to vanilla clears old extra lead contact anchors");
        Minecraft.getInstance().level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        for (int i = 0; i < 90; i++) { modelPose.invoke(null, player, frame(player)); Thread.sleep(8); }
        check((float) weight.invoke(null, player.getUUID(), right, "ButtonPress") < 0.01F
                && (float) weight.invoke(null, player.getUUID(), left, "ButtonPress") < 0.01F, "both contacts release through native fades");
    }

    private static void verifyNativePushing(RemotePlayer player) throws Exception {
        Object holder = type("galena.oreganized.plumbum.index.PlumbumAttachmentTypes").getField("LAST_PUSH_TIME").get(null);
        @SuppressWarnings("unchecked")
        var attachment = (net.neoforged.neoforge.attachment.AttachmentType<Long>) holder.getClass().getMethod("get").invoke(holder);
        player.setData(attachment, player.level().getGameTime());
        HumanoidModel<RemotePlayer> model = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER));
        Method right = HumanoidModel.class.getDeclaredMethod("poseRightArm", net.minecraft.world.entity.LivingEntity.class);
        Method left = HumanoidModel.class.getDeclaredMethod("poseLeftArm", net.minecraft.world.entity.LivingEntity.class);
        right.setAccessible(true); left.setAccessible(true);
        right.invoke(model, player); left.invoke(model, player);
        check((model.rightArm.xRot == -1.0F && model.leftArm.xRot == -1.0F) != PATCHED,
                "native pushing no longer forces constant third-person arms with TNM");
    }

    private static boolean armsClaimed(AbstractClientPlayer player) throws Exception {
        return (boolean) type("strm.touchnmotion.compat.BodyClaims").getMethod("arms", UUID.class).invoke(null, player.getUUID());
    }

    private static Object frame(AbstractClientPlayer player) throws Exception {
        Matrix4f transform = new Matrix4f().translation((float)player.getX(), (float)player.getY() + 1.5F, (float)player.getZ())
                .rotateY(-(float)Math.toRadians(player.yBodyRot))
                .scale(0.9375F, -0.9375F, -0.9375F);
        return FRAME.getMethod("capture", Matrix4f.class, Vec3.class).invoke(null, transform, Vec3.ZERO);
    }

    private static void lookAt(AbstractClientPlayer player) throws Exception {
        BlockState block = player.level().getBlockState(targetPos);
        Vec3 point = Vec3.atCenterOf(targetPos);
        if (block.getBlock() instanceof LeverBlock) {
            point = block.getShape(player.level(), targetPos).bounds().getCenter()
                    .add(targetPos.getX(), targetPos.getY(), targetPos.getZ());
        }
        aimAt(player, point);
        if (block.getBlock() instanceof LeverBlock && !hitsTarget(player)) {
            // FWA's moving outline can differ from the instantaneous state shape.
            // Find a real ray hit on the drawn lever rather than inventing a hitResult.
            for (double x : new double[] {0.25, 0.5, 0.75})
                for (double y : new double[] {0.1, 0.3, 0.5, 0.7, 0.9})
                    for (double z : new double[] {0.1, 0.4, 0.7, 0.9}) {
                        aimAt(player, new Vec3(targetPos.getX() + x, targetPos.getY() + y, targetPos.getZ() + z));
                        if (hitsTarget(player)) return;
                    }
            throw new AssertionError("Could not aim at actual lever outline " + targetPos);
        }
    }

    private static boolean hitsTarget(AbstractClientPlayer player) {
        var hit = player.pick(3, 1, false);
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                && targetPos.equals(((BlockHitResult)hit).getBlockPos());
    }

    private static void aimAt(AbstractClientPlayer player, Vec3 point) {
        Vec3 delta = point.subtract(player.getEyePosition());
        float yaw = (float)Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float pitch = (float)-Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance()));
        player.setYRot(yaw); player.yRotO = yaw; player.yBodyRot = yaw; player.yBodyRotO = yaw;
        player.yHeadRot = yaw; player.yHeadRotO = yaw;
        player.setXRot(pitch); player.xRotO = pitch;
    }

    private static RemotePlayer player(BlockPos pos, double side) {
        Minecraft mc = Minecraft.getInstance();
        RemotePlayer player = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "LeadCheck"));
        player.setId(123456790 + checks);
        player.setPos(pos.getX() + 0.5 + side, pos.getY() - 1, pos.getZ() - 0.6);
        player.xOld = player.getX(); player.yOld = player.getY(); player.zOld = player.getZ();
        player.xo = player.getX(); player.yo = player.getY(); player.zo = player.getZ();
        player.setYRot(0); player.yRotO = 0; player.yBodyRot = 0; player.yBodyRotO = 0;
        player.setXRot(15); player.xRotO = 15;
        player.setOnGround(true);
        mc.level.addEntity(player);
        return player;
    }

    private static int arms(List<Object> candidates) throws Exception {
        int count = 0;
        for (Object c : candidates) count += ((Map<?, ?>) CANDIDATE.getMethod("aims").invoke(c)).size();
        return count;
    }

    private static float[] angles(List<Object> candidates) throws Exception {
        Object c = candidates.get(0);
        return (float[]) ((Map<?, ?>) CANDIDATE.getMethod("aims").invoke(c)).values().iterator().next();
    }

    private static float distance(float[] a, float[] b) {
        float sum = 0;
        for (int i = 0; i < a.length; i++) sum += Math.abs(a[i] - b[i]);
        return sum;
    }

    private static Block find(String suffix) {
        return BuiltInRegistries.BLOCK.stream().filter(block -> block.getClass().getName()
                .equals("galena.oreganized.plumbum.world.block." + suffix)).findFirst().orElseThrow();
    }

    private static Class<?> type(String name) {
        try { return Class.forName(name); }
        catch (ClassNotFoundException failure) { throw new IllegalStateException(failure); }
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
