// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.ragdollsmoke;

import dev.leo.sableplayerragdoll.mob.client.EmfVanillaModelCompat;
import dev.leo.sableplayerragdoll.mob.model.RenderedModelExtractor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.SheepModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.world.entity.EntityType;
import java.util.List;

public final class MouthChecks {
    private static int checks;

    public static void run() throws Exception {
        var mc = Minecraft.getInstance();
        boolean missing = Boolean.getBoolean("ragdollSmoke.mouthMissingExpected");
        for (EntityModel<?> model : List.of(new SheepModel<>(mc.getEntityModels().bakeLayer(ModelLayers.SHEEP)),
                new VillagerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.VILLAGER)))) {
            var original = RenderedModelExtractor.extract(model);
            var source = original.parts().stream().filter(part -> part.name().contains("mouth"))
                    .flatMap(part -> part.quads().stream()).toList();
            check(source.size() == 1, "loaded independent mouth plane for " + model.getClass().getSimpleName());
            try (var scope = EmfVanillaModelCompat.enter(model)) {
                var head = RenderedModelExtractor.extract(model).parts().stream().filter(part -> part.name().equals("head")).findFirst().orElseThrow();
                // Both native heads have six faces and Fresh has four eye faces.
                int brows = model instanceof VillagerModel<?> ? 1 : 0;
                check(head.quads().size() == (missing ? 10 : 11 + brows), "only the intended facial meshes are attached");
                if (!missing) {
                    var mouth = head.quads().get(10);
                    check(mouth.normalZ() < -.99, "mouth faces out from the physical head");
                    check(mouth.vertices().stream().map(v -> v.u() + ":" + v.v()).sorted().toList()
                            .equals(source.getFirst().vertices().stream().map(v -> v.u() + ":" + v.v()).sorted().toList()), "mouth UVs preserved");
                }
            }
            check(RenderedModelExtractor.extract(model).equals(original), "live face restored after compatibility scope");
        }
        for (boolean baby : new boolean[]{false, true}) {
            for (int visible : new int[]{NativeEyeRender.compareMouth(EntityType.SHEEP, baby, false),
                    NativeEyeRender.compareMouth(EntityType.SHEEP, baby, true), NativeEyeRender.compareMouth(EntityType.VILLAGER, baby, false)})
                check(missing ? visible == 0 : visible >= 20, "mouth pixels visible through native renderer and layers");
        }
        System.out.println("RAGDOLL MOUTH " + (missing ? "BASELINE" : "PATCHED") + " PASS: " + checks + " checks");
    }

    private static void check(boolean value, String message) { checks++; if (!value) throw new AssertionError(message); }
}
