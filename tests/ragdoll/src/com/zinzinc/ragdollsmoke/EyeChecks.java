// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.ragdollsmoke;

import dev.leo.sableplayerragdoll.mob.client.EmfVanillaModelCompat;
import dev.leo.sableplayerragdoll.mob.model.RenderedModelExtractor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PigModel;
import net.minecraft.client.model.SheepModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import dev.leo.sableplayerragdoll.mob.model.ExtractedMobModel;
import java.util.List;
import java.util.Map;

public final class EyeChecks {
    private static int checks;

    public static void run() throws Exception {
        var mc = Minecraft.getInstance();
        boolean missing = Boolean.getBoolean("ragdollSmoke.eyeMissingExpected");
        for (EntityModel<?> model : java.util.List.of(new PigModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PIG)),
                new SheepModel<>(mc.getEntityModels().bakeLayer(ModelLayers.SHEEP)))) {
            var original = RenderedModelExtractor.extract(model);
            var sourceEyes = original.parts().stream().filter(part -> part.name().contains("eye") || part.name().contains("pupil"))
                    .flatMap(part -> part.quads().stream()).toList();
            check(sourceEyes.size() == 4, "Fresh eye whites and pupils loaded for " + model.getClass().getSimpleName());
            try (var scope = EmfVanillaModelCompat.enter(model)) {
                var head = RenderedModelExtractor.extract(model).parts().stream().filter(part -> part.name().equals("head")).findFirst().orElseThrow();
                var field = model.getClass().getSuperclass().getDeclaredField("head"); field.setAccessible(true);
                ModelPart part = (ModelPart) field.get(model);
                var cubes = ModelPart.class.getDeclaredField("cubes"); cubes.setAccessible(true);
                var polygons = ModelPart.Cube.class.getDeclaredField("polygons"); polygons.setAccessible(true);
                int base = 0;
                for (var cube : (List<ModelPart.Cube>) cubes.get(part)) base += ((Object[]) polygons.get(cube)).length;
                var eyes = head.quads().subList(base, base + 4);
                check(uvs(eyes).equals(uvs(sourceEyes)), "original eye UVs retained");
                if (missing) {
                    check(eyes.stream().allMatch(quad -> Math.abs(quad.normalZ()) < .01), "baseline eye planes incorrectly inherit body rotation");
                } else {
                    check(eyes.stream().allMatch(quad -> quad.normalZ() < -.99), "eye planes face out from the physical head");
                    ModelPart.Cube main = ((List<ModelPart.Cube>) cubes.get(part)).stream().max(java.util.Comparator.comparingDouble(cube ->
                            (cube.maxX - cube.minX) * (cube.maxY - cube.minY) * (cube.maxZ - cube.minZ))).orElseThrow();
                    float front = head.pose().z() + main.minZ;
                    for (var quad : eyes) for (var vertex : quad.vertices()) {
                        check(vertex.z() < front && vertex.z() > front - .02, "eye card sits just outside the head face");
                        check(vertex.x() >= head.pose().x() + main.minX - .02 && vertex.x() <= head.pose().x() + main.maxX + .02
                                && vertex.y() >= head.pose().y() + main.minY - .02 && vertex.y() <= head.pose().y() + main.maxY + .02,
                                "eye card stays inside face outline");
                    }
                }
            }
            check(RenderedModelExtractor.extract(model).equals(original), "live Fresh geometry restored after ragdoll scope");
        }
        for (boolean baby : new boolean[]{false, true}) {
            for (int visible : new int[]{NativeEyeRender.compare(net.minecraft.world.entity.EntityType.PIG, baby, false),
                    NativeEyeRender.compare(net.minecraft.world.entity.EntityType.SHEEP, baby, false),
                    NativeEyeRender.compare(net.minecraft.world.entity.EntityType.SHEEP, baby, true)})
                check(missing ? visible == 0 : visible >= 40, "native ragdoll renderer draws eye pixels, including wool and baby transforms");
        }
        System.out.println("RAGDOLL EYE " + (missing ? "BASELINE" : "PATCHED") + " PASS: " + checks + " checks");
    }

    private static Map<String, Long> uvs(List<ExtractedMobModel.TexturedQuad> quads) {
        return quads.stream().flatMap(quad -> quad.vertices().stream()).map(v -> v.u() + ":" + v.v())
                .collect(java.util.stream.Collectors.groupingBy(java.util.function.Function.identity(), java.util.stream.Collectors.counting()));
    }
    private static void check(boolean value, String message) { checks++; if (!value) throw new AssertionError(message); }
}
