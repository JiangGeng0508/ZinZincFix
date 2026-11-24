// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Keeps neutral eye geometry on the preserved head without adding physics bodies. */
public final class EmfRagdollEyes {
    private static final Field POLYGONS = cubeField();
    private EmfRagdollEyes() {}

    static Capture capture(EntityModel<?> model) {
        ModelPart head = head(model);
        if (head == null) return new Capture(null, List.of());
        List<Eye> eyes = new ArrayList<>();
        for (ModelPart root : roots(model))
            collect(root, "", false, new Matrix4f(), new IdentityHashMap<>(), eyes);
        return new Capture(head, List.copyOf(eyes));
    }

    public static <T> List<T> collisionQuads(ModelPart part, List<T> quads) {
        List<ModelPart.Cube> cubes = EmfRagdollCompat.cubes(part);
        if (cubes.stream().noneMatch(cube -> cube instanceof EyeCube)) return quads;
        int count = 0;
        try {
            for (ModelPart.Cube cube : cubes) if (!(cube instanceof EyeCube))
                count += ((Object[]) POLYGONS.get(cube)).length;
        } catch (IllegalAccessException failure) { throw new IllegalStateException(failure); }
        // Base cubes precede the cosmetic cubes; only base geometry defines
        // collider size, mass and the original skeleton's attachment roles.
        return quads.subList(0, Math.min(count, quads.size()));
    }

    private static List<ModelPart> roots(EntityModel<?> model) {
        if (model instanceof HierarchicalModel<?> hierarchical) return List.of(hierarchical.root());
        return EmfRagdollCompat.renderEntries(model);
    }

    private static ModelPart head(EntityModel<?> model) {
        for (String name : List.of("head", "headParts")) {
            for (Class<?> type = model.getClass(); type != null; type = type.getSuperclass()) {
                try {
                    Field field = type.getDeclaredField(name);
                    if (!ModelPart.class.isAssignableFrom(field.getType())) continue;
                    field.setAccessible(true); return (ModelPart) field.get(model);
                } catch (NoSuchFieldException ignored) { }
                catch (IllegalAccessException failure) { throw new IllegalStateException(failure); }
            }
        }
        return null;
    }

    private static void collect(ModelPart part, String name, boolean eyeBranch, Matrix4f parent,
            Map<ModelPart, Matrix4f> poses, List<Eye> eyes) {
        if (poses.containsKey(part)) return;
        Matrix4f pose = transform(parent, part);
        poses.put(part, pose);
        String id = name.toLowerCase(Locale.ROOT);
        boolean eye = eyeBranch || id.contains("eye") || id.contains("pupil");
        if (eye) for (ModelPart.Cube cube : EmfRagdollCompat.cubes(part)) eyes.add(new Eye(cube, pose));
        EmfRagdollCompat.children(part).forEach((childName, child) -> collect(child, childName, eye, pose, poses, eyes));
    }

    private static Matrix4f transform(Matrix4f parent, ModelPart part) {
        var initial = part.getInitialPose();
        // Use neutral model poses rather than a previous entity's blink, look
        // direction or animated squash; the ragdoll supplies its head motion.
        return new Matrix4f(parent).translate(initial.x / 16, initial.y / 16, initial.z / 16)
                .rotateZYX(initial.zRot, initial.yRot, initial.xRot);
    }

    private static Field cubeField() {
        try { Field field = ModelPart.Cube.class.getDeclaredField("polygons"); field.setAccessible(true); return field; }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
    }

    private record Eye(ModelPart.Cube cube, Matrix4f pose) {}

    static record Capture(ModelPart head, List<Eye> eyes) {
        void attach(EntityModel<?> model) {
            if (head == null || eyes.isEmpty()) return;
            // Composite heads (for example horses) also contain a neck. Bind
            // cosmetics to the actual head child after restoring the skeleton.
            ModelPart anchor = EmfRagdollCompat.children(head).getOrDefault("head", head);
            if (EmfRagdollCompat.cubes(anchor).isEmpty()) return;
            Map<ModelPart, Matrix4f> poses = new IdentityHashMap<>();
            for (ModelPart root : roots(model)) collect(root, "", false, new Matrix4f(), poses, new ArrayList<>());
            Matrix4f headPose = poses.get(anchor);
            if (headPose == null) return;
            Matrix4f inverse = new Matrix4f(headPose).invert();
            List<ModelPart.Cube> cubes = new ArrayList<>(EmfRagdollCompat.cubes(anchor));
            if (cubes.stream().anyMatch(cube -> cube instanceof EyeCube)) return;
            for (Eye eye : eyes) cubes.add(new EyeCube(eye.cube, new Matrix4f(inverse).mul(eye.pose)));
            EmfRagdollCompat.setCubes(anchor, cubes);
        }
    }

    private static final class EyeCube extends ModelPart.Cube {
        private final ModelPart.Cube source;
        private final Matrix4f transform;
        private final Matrix3f normal;

        EyeCube(ModelPart.Cube source, Matrix4f transform) {
            super(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, 16, 16, Set.of());
            this.source = source; this.transform = transform;
            this.normal = new Matrix3f(transform).invert().transpose();
        }

        @Override
        public void compile(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay, int color) {
            PoseStack.Pose transformed = pose.copy();
            transformed.pose().mul(transform); transformed.normal().mul(normal);
            source.compile(transformed, consumer, light, overlay, color);
        }
    }
}
