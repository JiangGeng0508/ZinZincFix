// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import com.zinzinc.chorefix.ZinZincFix;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Extends TNM's own passive contact, without reserving arms or writing a pose. */
public final class TouchNMotionLeadCompat {
    private static boolean failed;
    private TouchNMotionLeadCompat() {}

    public static boolean ownsLeadHand(UUID uuid, Object hand) {
        if (failed) return false;
        try {
            Api api = Holder.API;
            Object state = api.fresh.invoke(api.buttonStates.get(null), uuid);
            BlockPos pos = state == null ? null : (BlockPos) api.buttonTarget.get(state);
            var level = Minecraft.getInstance().level;
            return pos != null && level != null && level.getBlockState(pos).getBlock().getClass().getName()
                    .equals("galena.oreganized.plumbum.world.block.SturdyLeverBlock")
                    && (float) api.weight.invoke(null, uuid, hand, "ButtonPress") > 0.01F
                    && !(boolean) api.releasing.invoke(null, uuid, hand, "ButtonPress");
        } catch (ReflectiveOperationException | LinkageError failure) {
            reportFailure(failure); return false;
        }
    }

    public static boolean reachBoth(UUID uuid, Function<String, ModelPart> parts, boolean right,
            Vector3f target, float weight, Object state) {
        if (failed) return false;
        try {
            Api api = Holder.API;
            if (!ownsLeadHand(uuid, right ? api.left : api.right)) return false;
            // Use TNM's existing two-hand fit, clock, limits, support and smoothing.
            api.twoHandReach.invoke(null, parts, right, target, target, weight, state);
            return true;
        } catch (ReflectiveOperationException | LinkageError failure) {
            reportFailure(failure); return false;
        }
    }

    public static void expand(Object context, List<Object> candidates, Object provider) {
        if (failed || candidates.isEmpty()) return;
        try {
            Api api = Holder.API;
            AbstractClientPlayer player = (AbstractClientPlayer) api.player.invoke(context);
            Object frame = api.frame.invoke(context);
            String source = (String) api.id.invoke(provider);
            // ButtonPress normally aims its own hand without HandContacts.
            // Remove the last extra anchor before selecting the next target:
            // otherwise a hand switching back to a vanilla lever could be pulled
            // toward the old lead lever by the remembered secondary contact.
            if (source.equals("ButtonPress")) {
                api.forget.invoke(null, context, source, api.right);
                api.forget.invoke(null, context, source, api.left);
            }
            for (int i = 0, count = candidates.size(); i < count; i++) {
                Object candidate = candidates.get(i);
                if (!source.equals(api.source.invoke(candidate))) continue;
                Object target = api.target.invoke(candidate);
                if (!api.contact.isInstance(target)) continue;
                BlockPos pos = (BlockPos) api.block.get(target);
                BlockState block = player.level().getBlockState(pos);
                String name = block.getBlock().getClass().getName();
                boolean lever = name.equals("galena.oreganized.plumbum.world.block.SturdyLeverBlock");
                boolean door = name.equals("galena.oreganized.plumbum.world.block.LeadDoorBlock")
                        || name.equals("galena.oreganized.content.block.LeadDoorBlock");
                if (!lever && !door) continue;
                @SuppressWarnings("unchecked")
                Map<Object, float[]> aims = (Map<Object, float[]>) api.aims.invoke(candidate);
                if (aims.size() != 1) continue;
                Object other = aims.containsKey(api.right) ? api.left : api.right;
                // A native two-leaf door contact already has a target for each hand.
                boolean occupied = false;
                for (Object existing : candidates) {
                    if (source.equals(api.source.invoke(existing))
                            && ((Map<?, ?>) api.aims.invoke(existing)).containsKey(other)) occupied = true;
                }
                if (occupied) continue;
                Object space = api.space.get(target);
                Object aim;
                Vec3 point;
                if (lever) {
                    Object hand = api.hand.invoke(null, player, frame, pos, block, other == api.right);
                    if (hand == null) continue; // Retain TNM's nearest reachable hand.
                    aim = api.handAim.invoke(hand);
                    Object state = api.fresh.invoke(api.buttonStates.get(null), player.getUUID());
                    if (state == null) continue;
                    point = (Vec3) api.jointWorld.invoke(frame, api.buttonPoint.get(state));
                } else {
                    Vec3 localPlayer = (Vec3) api.tickToLocal.invoke(space, player.position());
                    Vec3 local = (Vec3) api.doorGrip.invoke(null, player.level(), localPlayer, pos, block);
                    point = (Vec3) api.toWorld.invoke(space, local);
                    Vector3f shoulder = other == api.right ? api.rightShoulder : api.leftShoulder;
                    Vector3f relative = (Vector3f) api.relative.invoke(frame, point, shoulder);
                    if (relative.z > 6.0F) continue;
                    aim = api.solve.invoke(null, frame, shoulder, point, 11.0F, 0.0F, 0.0F);
                    if (aim == null || (float) api.reach.invoke(aim) > 1.9F) continue;
                }
                Map<Object, float[]> extra = Map.of(other,
                        new float[] {(float) api.x.invoke(aim), (float) api.y.invoke(aim)});
                Object expanded = api.candidate.newInstance(source, api.category.invoke(candidate),
                        api.priority.invoke(candidate), extra, api.confidence.invoke(candidate),
                        api.timing.invoke(candidate), target, api.swing.invoke(candidate));
                // The native hand stage solves this contact after support, and its
                // arbiter retains ownership, transitions, occupied-hand rules and release.
                api.remember.invoke(null, context, source, other, point, space);
                // Keep the primary candidate intact: an occupied second hand
                // must not prevent the original nearest hand from reaching.
                candidates.add(expanded);
            }
        } catch (ReflectiveOperationException | LinkageError failure) {
            reportFailure(failure);
        }
    }

    private static void reportFailure(Throwable failure) {
        if (!failed) ZinZincFix.LOGGER.warn("Could not extend Touch'n Motion lead contacts; retaining native contacts", failure);
        failed = true;
    }

    private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name); field.setAccessible(true); return field;
    }

    private static Method method(Class<?> type, String name, Class<?>... args) throws ReflectiveOperationException {
        Method method = type.getDeclaredMethod(name, args); method.setAccessible(true); return method;
    }

    private static final class Api {
        final Class<?> contact = Class.forName("strm.touchnmotion.interaction.ContactTarget");
        final Class<?> context = Class.forName("strm.touchnmotion.interaction.InteractionContext");
        final Class<?> frameType = Class.forName("strm.emfcompat.core.ik.IKFrame");
        final Class<?> effector = Class.forName("strm.touchnmotion.interaction.Effector");
        final Class<?> spaceType = Class.forName("strm.touchnmotion.interaction.SubLevels$Space");
        final Class<?> candidateType = Class.forName("strm.touchnmotion.interaction.Candidate");
        final Class<?> button = Class.forName("strm.touchnmotion.buttonpress.ButtonPress");
        final Class<?> state = Class.forName("strm.touchnmotion.buttonpress.ButtonPress$State");
        final Class<?> ik = Class.forName("strm.emfcompat.core.ik.IKResult");
        final Object right = effector.getField("RIGHT_ARM").get(null), left = effector.getField("LEFT_ARM").get(null);
        final Class<?> skeleton = Class.forName("strm.emfcompat.core.ik.Skeleton");
        final Vector3f rightShoulder = (Vector3f) skeleton.getField("RIGHT_SHOULDER").get(null);
        final Vector3f leftShoulder = (Vector3f) skeleton.getField("LEFT_SHOULDER").get(null);
        final Method player = context.getMethod("player"), frame = context.getMethod("frame");
        final Method id = Class.forName("strm.touchnmotion.interaction.InteractionProvider").getMethod("id");
        final Method source = candidateType.getMethod("source"), target = candidateType.getMethod("target");
        final Method aims = candidateType.getMethod("aims"), category = candidateType.getMethod("category");
        final Method priority = candidateType.getMethod("priority"), confidence = candidateType.getMethod("confidence");
        final Method timing = candidateType.getMethod("timing"), swing = candidateType.getMethod("swing");
        final Field block = field(contact, "block"), space = field(contact, "space");
        final Field buttonStates = field(button, "STATES"), buttonPoint = field(state, "button");
        final Field buttonTarget = field(state, "target");
        final Method fresh = buttonStates.getType().getMethod("fresh", java.util.UUID.class);
        final Method hand = method(button, "hand", AbstractClientPlayer.class, frameType, BlockPos.class, BlockState.class, boolean.class);
        final Method handAim = method(Class.forName("strm.touchnmotion.buttonpress.ButtonPress$Hand"), "aim");
        final Method jointWorld = frameType.getMethod("jointWorld", Vector3f.class);
        final Method relative = frameType.getMethod("relativeToJoint", Vec3.class, Vector3f.class);
        final Method tickToLocal = spaceType.getMethod("tickToLocal", Vec3.class), toWorld = spaceType.getMethod("toWorld", Vec3.class);
        final Method doorGrip = method(Class.forName("strm.touchnmotion.doorhold.DoorHold"), "doorGrip", Level.class, Vec3.class, BlockPos.class, BlockState.class);
        final Method solve = Class.forName("strm.emfcompat.core.ik.OneBoneIK").getMethod("solveXY", frameType, Vector3f.class, Vec3.class, float.class, float.class, float.class);
        final Method x = ik.getMethod("x"), y = ik.getMethod("y"), reach = ik.getMethod("reach");
        final Method remember = Class.forName("strm.touchnmotion.interaction.HandContacts").getMethod("remember", context, String.class, effector, Vec3.class, spaceType);
        final Method forget = Class.forName("strm.touchnmotion.interaction.HandContacts").getMethod("forget", context, String.class, effector);
        final Class<?> runtime = Class.forName("strm.touchnmotion.interaction.InteractionRuntime");
        final Method weight = runtime.getMethod("weight", UUID.class, effector, String.class);
        final Method releasing = runtime.getMethod("releasing", UUID.class, effector, String.class);
        final Method twoHandReach = Class.forName("strm.touchnmotion.torso.LowReach").getMethod("apply",
                Function.class, boolean.class, Vector3f.class, Vector3f.class, float.class,
                Class.forName("strm.touchnmotion.torso.LowReach$State"));
        final Constructor<?> candidate = candidateType.getDeclaredConstructor(String.class,
                Class.forName("strm.touchnmotion.interaction.Category"), int.class, Map.class, float.class,
                Class.forName("strm.touchnmotion.interaction.Candidate$Timing"), Object.class,
                Class.forName("strm.touchnmotion.interaction.Candidate$Swing"));
        Api() throws ReflectiveOperationException {}
    }

    private static final class Holder {
        static final Api API;
        static {
            try { API = new Api(); }
            catch (ReflectiveOperationException failure) { throw new ExceptionInInitializerError(failure); }
        }
    }
}
