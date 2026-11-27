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

/** Binds neutral facial geometry in the custom head's frame without adding physics bodies. */
public final class EmfRagdollEyes {
    private static final Field POLYGONS = cubeField();
    private static final java.util.regex.Pattern LIP_NAME = java.util.regex.Pattern.compile(
            "(?:^|_)(?:(?:upper|lower|left|right|r|l)_?)?lips?\\d*(?:_|$)");
    private static final ClassValue<Boolean> CUSTOM_PART = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) {
            for (Class<?> parent = type; parent != null; parent = parent.getSuperclass())
                if (parent.getName().equals("traben.entity_model_features.models.parts.EMFModelPartCustom")) return true;
            return false;
        }
    };
    private EmfRagdollEyes() {}

    static Capture capture(EntityModel<?> model) {
        ModelPart head = head(model);
        if (head == null) return new Capture(null, List.of());
        List<Eye> eyes = new ArrayList<>();
        Map<ModelPart, Matrix4f> poses = new IdentityHashMap<>();
        for (ModelPart root : roots(model))
            collect(root, root == head ? "head" : "", null, new Matrix4f(), null, poses, eyes);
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

    private static void collect(ModelPart part, String name, Feature branch, Matrix4f parent, HeadFrame head,
            Map<ModelPart, Matrix4f> poses, List<Eye> eyes) {
        if (poses.containsKey(part)) return;
        Matrix4f pose = transform(parent, part);
        poses.put(part, pose);
        String id = name.toLowerCase(Locale.ROOT);
        boolean customMouth = CUSTOM_PART.get(part.getClass()) && (id.contains("mouth") || id.contains("jaw")
                || LIP_NAME.matcher(id).find() || id.contains("tongue"));
        boolean customBrow = CUSTOM_PART.get(part.getClass()) && id.contains("brow");
        // A preserved vanilla upper_mouth (for example a horse's muzzle)
        // is already rendered by the skeleton and must not be copied again.
        Feature feature = customBrow ? Feature.BROW : id.contains("eye") || id.contains("pupil") ? Feature.EYE
                : customMouth ? Feature.MOUTH : branch;
        Bounds bounds = largestCube(part);
        // Fresh's villager face is a full head box in a part called "nose".
        // Its small nose2 child must not replace that frame.
        boolean faceBox = head == null && id.contains("nose") && bounds != null
                && bounds.maxX - bounds.x >= 4 && bounds.maxY - bounds.y >= 4 && bounds.maxZ - bounds.z >= 4;
        if (feature == null && (id.contains("head") || id.contains("skull") || faceBox) && bounds != null) head = new HeadFrame(pose, bounds);
        if (feature != null) for (ModelPart.Cube cube : EmfRagdollCompat.cubes(part)) eyes.add(new Eye(cube, pose, head, feature));
        HeadFrame owner = head;
        EmfRagdollCompat.children(part).forEach((childName, child) -> collect(child, childName, feature, pose, owner, poses, eyes));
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

    private static Bounds largestCube(ModelPart part) {
        ModelPart.Cube largest = null;
        float largestVolume = 0;
        for (ModelPart.Cube cube : EmfRagdollCompat.cubes(part)) {
            if (cube instanceof EyeCube) continue;
            float volume = (cube.maxX - cube.minX) * (cube.maxY - cube.minY) * (cube.maxZ - cube.minZ);
            // The main head box defines the face; a snout or hat must not
            // stretch eyes across the whole composite head's bounding box.
            if (volume > largestVolume) { largest = cube; largestVolume = volume; }
        }
        return largest == null ? null : new Bounds(largest.minX, largest.minY, largest.minZ, largest.maxX, largest.maxY, largest.maxZ);
    }

    private record Bounds(float x, float y, float z, float maxX, float maxY, float maxZ) {
        Matrix4f from(Bounds source) {
            return new Matrix4f().translate(x / 16, y / 16, z / 16)
                    .scale((maxX - x) / (source.maxX - source.x), (maxY - y) / (source.maxY - source.y),
                            (maxZ - z) / (source.maxZ - source.z))
                    .translate(-source.x / 16, -source.y / 16, -source.z / 16);
        }
    }
    private record HeadFrame(Matrix4f pose, Bounds bounds) {}
    private enum Feature { EYE, MOUTH, BROW }
    private record Eye(ModelPart.Cube cube, Matrix4f pose, HeadFrame head, Feature feature) {}

    static record Capture(ModelPart head, List<Eye> eyes) {
        void attach(EntityModel<?> model) {
            if (head == null || eyes.isEmpty()) return;
            // Composite heads (for example horses) also contain a neck. Bind
            // cosmetics to the actual head child after restoring the skeleton.
            ModelPart anchor = EmfRagdollCompat.children(head).getOrDefault("head", head);
            if (EmfRagdollCompat.cubes(anchor).isEmpty()) return;
            Map<ModelPart, Matrix4f> poses = new IdentityHashMap<>();
            for (ModelPart root : roots(model)) collect(root, "", null, new Matrix4f(), null, poses, new ArrayList<>());
            Matrix4f headPose = poses.get(anchor);
            if (headPose == null) return;
            Matrix4f inverse = new Matrix4f(headPose).invert();
            List<ModelPart.Cube> cubes = new ArrayList<>(EmfRagdollCompat.cubes(anchor));
            if (cubes.stream().anyMatch(cube -> cube instanceof EyeCube)) return;
            Bounds target = largestCube(anchor);
            for (Eye eye : eyes.stream().sorted(java.util.Comparator.comparing(Eye::feature)).toList()) {
                // Fresh's head2 can live below a rotated body. Undo that
                // entire parent chain before fitting its face onto this head.
                Matrix4f transform = eye.head == null || target == null ? new Matrix4f(inverse).mul(eye.pose)
                        : target.from(eye.head.bounds).mul(new Matrix4f(eye.head.pose).invert()).mul(eye.pose);
                cubes.add(switch (eye.feature) {
                    case EYE -> new EyeCube(eye.cube, transform);
                    case MOUTH -> new MouthCube(eye.cube, transform);
                    case BROW -> new BrowCube(eye.cube, transform);
                });
            }
            EmfRagdollCompat.setCubes(anchor, cubes);
        }
    }

    private static class EyeCube extends ModelPart.Cube {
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

    private static final class MouthCube extends EyeCube {
        MouthCube(ModelPart.Cube source, Matrix4f transform) { super(source, transform); }

        @Override
        public void compile(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay, int color) {
            super.compile(pose, consumer, light, overlay, color);
        }
    }

    private static final class BrowCube extends EyeCube {
        BrowCube(ModelPart.Cube source, Matrix4f transform) { super(source, transform); }

        @Override
        public void compile(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay, int color) {
            super.compile(pose, consumer, light, overlay, color);
        }
    }
}
