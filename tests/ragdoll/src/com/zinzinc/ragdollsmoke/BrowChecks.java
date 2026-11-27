// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.ragdollsmoke;

import dev.leo.sableplayerragdoll.mob.client.EmfVanillaModelCompat;
import dev.leo.sableplayerragdoll.mob.model.RenderedModelExtractor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import java.util.List;

public final class BrowChecks {
    private static int checks;

    public static void run() throws Exception {
        var mc = Minecraft.getInstance();
        boolean missing = Boolean.getBoolean("ragdollSmoke.browMissingExpected");
        var types = List.of(EntityType.VILLAGER, EntityType.PILLAGER, EntityType.VINDICATOR, EntityType.EVOKER,
                EntityType.WITCH, EntityType.RAVAGER, EntityType.ILLUSIONER, EntityType.ZOMBIE_VILLAGER);
        for (var type : types) {
            var entity = (LivingEntity) type.create(mc.level);
            var model = ((LivingEntityRenderer) mc.getEntityRenderDispatcher().getRenderer(entity)).getModel();
            var original = RenderedModelExtractor.extract(model);
            var source = original.parts().stream().filter(part -> part.name().contains("brow"))
                    .flatMap(part -> part.quads().stream()).toList();
            check(!source.isEmpty(), "Fresh brow meshes loaded for " + type);
            try (var scope = EmfVanillaModelCompat.enter(model)) {
                var head = RenderedModelExtractor.extract(model).parts().stream().filter(part -> part.name().equals("head")).findFirst().orElseThrow();
                if (!missing) {
                    var brows = head.quads().subList(head.quads().size() - source.size(), head.quads().size());
                    check(brows.stream().allMatch(quad -> quad.normalZ() < -.99), "brow planes face out from physical head");
                    check(brows.stream().flatMap(q -> q.vertices().stream()).map(v -> v.u() + ":" + v.v()).sorted().toList()
                            .equals(source.stream().flatMap(q -> q.vertices().stream()).map(v -> v.u() + ":" + v.v()).sorted().toList()), "original brow UVs preserved");
                }
            }
            check(RenderedModelExtractor.extract(model).equals(original), "live model restored after brow scope");
            int visible = NativeEyeRender.compareBrows(type, false);
            check(missing ? visible == 0 : visible >= 10, "brow pixels visible through native ragdoll renderer for " + type);
        }
        int child = NativeEyeRender.compareBrows(EntityType.VILLAGER, true);
        check(missing ? child == 0 : child >= 10, "baby villager eyebrows follow head transform");
        System.out.println("RAGDOLL BROW " + (missing ? "BASELINE" : "PATCHED") + " PASS: " + checks + " checks");
    }

    private static void check(boolean value, String message) { checks++; if (!value) throw new AssertionError(message); }
}
