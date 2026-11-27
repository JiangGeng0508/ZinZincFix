// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.ragdollsmoke;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zinzinc.chorefix.client.EmfRagdollCompat;
import com.zinzinc.chorefix.client.TimeScaleEmfCompat;
import dev.leo.sableplayerragdoll.block.entity.RagdollPartBlockEntity;
import dev.leo.sableplayerragdoll.mob.block.entity.MobRagdollPartBlockEntity;
import dev.leo.sableplayerragdoll.mob.client.EmfVanillaModelCompat;
import dev.leo.sableplayerragdoll.mob.model.ExtractedMobModel;
import dev.leo.sableplayerragdoll.mob.model.RenderedModelExtractor;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ChickenModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.HorseModel;
import net.minecraft.client.model.PigModel;
import net.minecraft.client.model.SheepModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.ZombieModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import traben.entity_model_features.models.animation.math.EMFMath;
import traben.entity_model_features.models.animation.state.EMFState;
import traben.entity_model_features.models.parts.EMFModelPartRoot;
import traben.entity_model_features.models.parts.EMFModelPartWithState;
import traben.entity_texture_features.features.state.ETFEntityRenderState;
import traben.entity_texture_features.features.state.ETFState;
import traben.entity_texture_features.utils.ETFEntity;

public final class ClientChecks {
    public static boolean testingPlaceholder;
    public static int placeholderCalls;
    private static int phase, frames, checks, mobFrames, playerFrames;
    private static volatile int[] mobIds;
    private static final Set<String> rendered = new HashSet<>(), replayed = new HashSet<>();
    private static final List<Mob> serverMobs = new ArrayList<>();
    private static final Set<String> EXPECTED = Set.of("minecraft:zombie", "minecraft:pig", "minecraft:sheep", "minecraft:chicken", "minecraft:villager");

    public static void installCorpseLifetimeGuard() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ClientChecks::keepTestCorpse);
    }

    private static void keepTestCorpse(dev.leo.sableplayerragdoll.mob.api.MobRagdollEndEvent event) {
        if (!serverMobs.contains(event.entity()) || event.reason() != dev.leo.sableplayerragdoll.mob.api.MobRagdollEndEvent.Reason.ENTITY_DEATH) return;
        var level = (net.minecraft.server.level.ServerLevel) event.entity().level();
        // Native death corpses last only five seconds. Resource reloads can
        // take longer on a busy machine, so preserve only this test's corpses.
        for (var block : dev.leo.sableplayerragdoll.physics.RagdollBlockOwnership.loadedBlocks(level)) {
            if (block instanceof MobRagdollPartBlockEntity corpse) {
                corpse.ragdollIdentity().lifetime(level.getGameTime(), "TIMED", null, level.getGameTime() + 12_000);
                corpse.setChanged();
            }
        }
    }

    public static void frame() throws Exception {
        Minecraft mc = Minecraft.getInstance();
        if (phase == 0 && ++frames > 20) {
            if (Boolean.getBoolean("ragdollSmoke.eyeProbe")) {
                if (Boolean.getBoolean("ragdollSmoke.browProbe")) BrowChecks.run();
                if (Boolean.getBoolean("ragdollSmoke.mouthProbe")) MouthChecks.run();
                EyeChecks.run(); RagdollSmoke.finish(0); return;
            }
            boolean baseline = Boolean.getBoolean("ragdollSmoke.baseline");
            timingChecks(baseline);
            modelChecks(baseline);
            if (Boolean.getBoolean("ragdollSmoke.eyesBaseline")) {
                System.out.println("RAGDOLL EYES BASELINE PASS: Fresh eye geometry disappears in the preserved skeleton");
                RagdollSmoke.finish(0); return;
            }
            if (baseline) {
                System.out.println("RAGDOLL BASELINE PASS: exact block-entity cast, incompatible EMF scope and empty leaf reproduced");
                RagdollSmoke.finish(0); return;
            }
            mc.player.setYRot(0); mc.player.setXRot(15);
            phase = 1;
            mc.getSingleplayerServer().execute(() -> {
                try {
                    var server = mc.getSingleplayerServer();
                    var level = server.overworld();
                    var player = server.getPlayerList().getPlayers().getFirst();
                    level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                    level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                    level.setDayTime(18000);
                    int index = 0;
                    for (var type : List.of(EntityType.ZOMBIE, EntityType.PIG, EntityType.SHEEP, EntityType.CHICKEN, EntityType.VILLAGER)) {
                        Mob mob = (Mob) type.create(level);
                        mob.setNoAi(true);
                        mob.moveTo(player.getX() + (index++ - 2) * 1.5, player.getY(), player.getZ() + 5, 180, 0);
                        require(level.addFreshEntity(mob), "spawned test mob"); serverMobs.add(mob);
                    }
                    mobIds = serverMobs.stream().mapToInt(Entity::getId).toArray();
                } catch (Throwable failure) { failure.printStackTrace(); RagdollSmoke.finish(1); }
            });
        } else if (phase == 1 && mobIds != null && Arrays.stream(mobIds).allMatch(id -> mc.level.getEntity(id) != null)) {
            phase = 2; frames = 0;
            mc.getSingleplayerServer().execute(() -> {
                var player = mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst();
                for (var mob : serverMobs) mob.hurt(mob.damageSources().playerAttack(player), Float.MAX_VALUE);
            });
        } else if (phase == 2 && replayed.containsAll(EXPECTED) && ++frames > 30) {
            require(rendered.containsAll(EXPECTED), "all five mob ragdolls rendered");
            screenshot("mobs.png");
            System.out.println("RAGDOLL MOB PASS: original death/extraction/physics/replay render for " + replayed);
            phase = 3;
            mc.reloadResourcePacks().whenComplete((unused, error) -> mc.execute(() -> {
                try {
                    if (error != null) throw new AssertionError("Resource reload failed", error);
                    modelChecks(false); timingChecks(false); replayed.clear(); frames = 0; phase = 4;
                } catch (Throwable failure) { failure.printStackTrace(); RagdollSmoke.finish(1); }
            }));
        } else if (phase == 4 && replayed.containsAll(EXPECTED) && ++frames > 20) {
            screenshot("mobs-reloaded.png");
            System.out.println("RAGDOLL RELOAD PASS: all original mob render paths retained after reload");
            playerFrames = 0; phase = 5;
            mc.getSingleplayerServer().execute(() -> {
                var player = mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst();
                player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
            });
        } else if (phase == 5 && mc.player.isDeadOrDying() && playerFrames > 30) {
            screenshot("player-death.png");
            System.out.println("RAGDOLL PASS: " + checks + " checks; mob renders=" + mobFrames + "; player corpse renders=" + playerFrames);
            RagdollSmoke.finish(0);
        }
    }

    public static void mobRendered(MobRagdollPartBlockEntity entity) {
        if (phase < 2 || testingPlaceholder) return;
        if (entity.renderAnchor() && entity.entityType() != null && !entity.partName().isBlank())
            require(!entity.quads().isEmpty(), "no glass placeholder for " + entity.partName());
        if (entity.entityType() != null) rendered.add(entity.entityType().toString());
        mobFrames++;
    }

    public static void mobReplayRendered(MobRagdollPartBlockEntity entity) {
        if (phase >= 2 && entity.entityType() != null) replayed.add(entity.entityType().toString());
    }

    public static void playerRendered() { if (phase == 5) playerFrames++; }

    private static void timingChecks(boolean baseline) throws Exception {
        Method wrapper = Arrays.stream(EMFMath.class.getDeclaredMethods()).filter(method -> method.getName().contains("wrapPartialTick")).findFirst().orElseThrow();
        wrapper.setAccessible(true);
        var playerState = net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream()
                .filter(block -> block instanceof dev.leo.sableplayerragdoll.block.RagdollPartBlock).findFirst().orElseThrow().defaultBlockState();
        var mobState = net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream()
                .filter(block -> block instanceof dev.leo.sableplayerragdoll.mob.block.MobRagdollPartBlock).findFirst().orElseThrow().defaultBlockState();
        for (var entity : List.of(new RagdollPartBlockEntity(BlockPos.ZERO, playerState),
                new MobRagdollPartBlockEntity(BlockPos.ZERO, mobState),
                net.minecraft.world.level.block.entity.BlockEntityType.CHEST.create(BlockPos.ZERO, Blocks.CHEST.defaultBlockState()))) {
            entity.setLevel(Minecraft.getInstance().level);
            ETFState.mount(ETFEntityRenderState.forEntity((ETFEntity) (Object) entity));
            try {
                require(EMFState.emfEntity() == (Object) entity, "actual EMF block-entity context");
                for (boolean normal : new boolean[] {true, false}) {
                    Operation<Float> original = arguments -> {
                        require(arguments.length == 2 && arguments[0] == null && arguments[1].equals(normal), "original block tick arguments");
                        return 0.375F;
                    };
                    try {
                        float value = (float) wrapper.invoke(null, null, normal, original);
                        require(!baseline && value == 0.375F, "original block partial tick retained");
                    } catch (InvocationTargetException failure) {
                        require(baseline && failure.getCause() instanceof ClassCastException, "exact baseline cast failure");
                    }
                }
                if (!baseline) require(Float.isFinite(EMFMath.getTickDelta()), "actual EMF timing path");
            } finally { ETFState.unMount(); }
        }
        if (!baseline) {
            require(TimeScaleEmfCompat.entityOrNull(Minecraft.getInstance().player) == Minecraft.getInstance().player, "player identity retained");
            var zombie = new Zombie(Minecraft.getInstance().level);
            require(TimeScaleEmfCompat.entityOrNull(zombie) == zombie, "mob identity retained");
            ETFState.mount(ETFEntityRenderState.forEntity((ETFEntity) (Object) Minecraft.getInstance().player));
            try { require(Float.isFinite(EMFMath.getTickDelta()), "ordinary entity TimeScaleLib path"); }
            finally { ETFState.unMount(); }
        }
        System.out.println("RAGDOLL TIMING PASS: " + (baseline ? "baseline" : "patched"));
    }

    private static void modelChecks(boolean baseline) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        List<EntityModel<?>> models = List.of(new ZombieModel<>(mc.getEntityModels().bakeLayer(ModelLayers.ZOMBIE)),
                new PigModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PIG)), new ChickenModel<>(mc.getEntityModels().bakeLayer(ModelLayers.CHICKEN)),
                new VillagerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.VILLAGER)),
                new HorseModel<>(mc.getEntityModels().bakeLayer(ModelLayers.HORSE)),
                new SheepModel<>(mc.getEntityModels().bakeLayer(ModelLayers.SHEEP)));
        List<EntityModel<?>> plain = List.of(new ZombieModel<>(LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 64).bakeRoot()),
                new PigModel<>(PigModel.createBodyLayer(CubeDeformation.NONE).bakeRoot()), new ChickenModel<>(ChickenModel.createBodyLayer().bakeRoot()),
                new VillagerModel<>(LayerDefinition.create(VillagerModel.createBodyModel(), 64, 64).bakeRoot()),
                new HorseModel<>(LayerDefinition.create(HorseModel.createBodyMesh(CubeDeformation.NONE), 64, 64).bakeRoot()),
                new SheepModel<>(SheepModel.createBodyLayer().bakeRoot()));
        for (int i = 0; i < models.size(); i++) {
            EntityModel<?> model = models.get(i);
            model.young = false;
            plain.get(i).young = false;
            Set<ModelPart> parts = parts(model);
            Map<ModelPart, Snapshot> saved = new IdentityHashMap<>();
            parts.forEach(part -> saved.put(part, new Snapshot(part)));
            boolean hasEmf = parts.stream().anyMatch(part -> part instanceof EMFModelPartWithState);
            if (!Boolean.getBoolean("ragdollSmoke.vanilla")) require(hasEmf, "Fresh model actually loaded: " + model.getClass().getSimpleName());
            var originalEyes = RenderedModelExtractor.extract(model).parts().stream()
                    .filter(part -> part.name().startsWith("EMF_"))
                    .filter(part -> part.name().contains("eye") || part.name().contains("pupil") || part.name().contains("mouth")
                            || part.name().contains("brow")
                            || part.name().contains("jaw") || part.name().endsWith("_lip") || part.name().endsWith("_lips") || part.name().contains("tongue"))
                    .flatMap(part -> part.quads().stream()).toList();
            int eyeQuads = originalEyes.size();
            if (!baseline && !Boolean.getBoolean("ragdollSmoke.vanilla")) require(eyeQuads > 0, "original Fresh facial mesh exists");
            try (var first = EmfVanillaModelCompat.enter(model); var second = EmfVanillaModelCompat.enter(model)) {
                if (baseline) { require(!first.active(), "original EMF compatibility unavailable"); continue; }
                for (ModelPart part : parts(model)) if (part instanceof EMFModelPartWithState emf) require(emf.currentModelVariant == 0, "preserved vanilla state active");
                var expected = RenderedModelExtractor.extract(plain.get(i));
                var actual = RenderedModelExtractor.extract(model);
                if (!sameSkeleton(actual, expected)) {
                    StringBuilder debug = new StringBuilder();
                    for (var entry : Map.of("expected", expected, "actual", actual).entrySet()) {
                        debug.append(entry.getKey()).append('\n');
                        for (var part : entry.getValue().parts()) debug.append(part.name()).append(" parent=").append(part.parentName())
                                .append(" pose=").append(part.pose()).append(" boxes=").append(part.boxes()).append(" quads=").append(part.quads().size()).append('\n');
                    }
                    java.nio.file.Files.writeString(new File(mc.gameDirectory, "geometry-" + model.getClass().getSimpleName() + ".txt").toPath(), debug);
                }
                require(sameSkeleton(actual, expected), "native skeleton geometry: " + model.getClass().getSimpleName());
                require(sameSkeleton(RenderedModelExtractor.extractAnimated(model), RenderedModelExtractor.extractAnimated(plain.get(i))), "animated pose geometry");
                if (eyeQuads > 0) {
                    int extra = actual.parts().stream().mapToInt(part -> part.quads().size()).sum()
                            - expected.parts().stream().mapToInt(part -> part.quads().size()).sum();
                    System.out.println("RAGDOLL FACE: " + model.getClass().getSimpleName() + " original=" + eyeQuads + " retained=" + extra);
                    require(extra == (Boolean.getBoolean("ragdollSmoke.eyesBaseline") ? 0 : eyeQuads), "facial mesh retained on head");
                    if (!Boolean.getBoolean("ragdollSmoke.eyesBaseline")) {
                        var expectedParts = byName(expected);
                        var retained = actual.parts().stream().flatMap(part -> part.quads()
                                .subList(expectedParts.get(part.name()).quads().size(), part.quads().size()).stream()).toList();
                        require(eyeUVs(retained).equals(eyeUVs(originalEyes)), "facial UVs preserved while binding to the physical head");
                    }
                }
                // Close in the native renderer's forward order, while another
                // overlapping scope still owns these same parts.
                first.close();
                for (ModelPart part : parts(model)) if (part instanceof EMFModelPartWithState emf) require(emf.currentModelVariant == 0, "overlapping scope retained");
                var root = parts(model).stream().filter(part -> part instanceof EMFModelPartWithState).map(part -> ((EMFModelPartWithState) part).getRoot()).filter(java.util.Objects::nonNull).findFirst().orElse(null);
                if (root != null) {
                    require(EmfRagdollCompat.isScopedRoot(root), "root scope active");
                    Field registered = EMFModelPartRoot.class.getDeclaredField("registeredSet"); registered.setAccessible(true);
                    var before = Set.copyOf((Set<?>) registered.get(root));
                    root.oneTimeRunnable();
                    require(before.equals(registered.get(root)), "no ragdoll type registration pollution");
                }
            }
            if (!baseline) for (var entry : saved.entrySet()) require(entry.getValue().same(entry.getKey()), "live Fresh model state restored");
            if (!baseline) {
                model.young = true; plain.get(i).young = true;
                try (var babyScope = EmfVanillaModelCompat.enter(model)) {
                    var actualBaby = RenderedModelExtractor.extract(model);
                    var expectedBaby = RenderedModelExtractor.extract(plain.get(i));
                    if (!sameSkeleton(actualBaby, expectedBaby)) {
                        StringBuilder debug = new StringBuilder("young=" + model.young + " expectedYoung=" + plain.get(i).young + "\n");
                        var transforms = Class.forName("dev.leo.sableplayerragdoll.mob.model.RenderedModelExtractor$AgeableTransforms");
                        var forModel = transforms.getDeclaredMethod("forModel", EntityModel.class); forModel.setAccessible(true);
                        debug.append("ACTUAL TRANSFORMS ").append(forModel.invoke(null, model)).append('\n');
                        debug.append("EXPECTED TRANSFORMS ").append(forModel.invoke(null, plain.get(i))).append('\n');
                        for (var entry : Map.of("actual", actualBaby, "expected", expectedBaby).entrySet()) {
                            debug.append(entry.getKey()).append('\n');
                            for (var part : entry.getValue().parts()) debug.append(part.name()).append(" pose=").append(part.pose()).append(" boxes=").append(part.boxes()).append('\n');
                        }
                        java.nio.file.Files.writeString(new File(mc.gameDirectory, "baby-" + model.getClass().getSimpleName() + ".txt").toPath(), debug);
                    }
                    require(sameSkeleton(actualBaby, expectedBaby), "baby skeleton geometry");
                }
                model.young = false; plain.get(i).young = false;
            }
        }
        var empty = RenderedModelExtractor.extract(new EmptyLeafModel());
        require(empty.parts().stream().anyMatch(part -> part.quads().isEmpty()) == baseline, "empty leaves cannot become glass body parts");
        var state = net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream()
                .filter(block -> block instanceof dev.leo.sableplayerragdoll.mob.block.MobRagdollPartBlock).findFirst().orElseThrow().defaultBlockState();
        var legacy = new MobRagdollPartBlockEntity(BlockPos.ZERO, state);
        legacy.setLevel(mc.level);
        require(legacy.renderAnchor(), "placeholder fixture is a render anchor");
        placeholderCalls = 0; testingPlaceholder = true;
        try {
            mc.getBlockEntityRenderDispatcher().getRenderer(legacy).render(legacy, 0, new PoseStack(), mc.renderBuffers().bufferSource(), 0xf000f0, 0);
            require((placeholderCalls > 0) == baseline, "old empty geometry does not draw blue glass");
        } finally { testingPlaceholder = false; }
        System.out.println("RAGDOLL MODEL PASS: " + (baseline ? "baseline" : "patched") + "; original model extraction and state restoration");
    }

    private static Set<ModelPart> parts(EntityModel<?> model) throws Exception {
        Set<ModelPart> result = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (Class<?> type = model.getClass(); type != null && type != Object.class; type = type.getSuperclass())
            for (Field field : type.getDeclaredFields()) if (!java.lang.reflect.Modifier.isStatic(field.getModifiers()) && ModelPart.class.isAssignableFrom(field.getType())) {
                field.setAccessible(true); collect((ModelPart) field.get(model), result);
            }
        return result;
    }

    private static Map<String, ExtractedMobModel.ExtractedPart> byName(ExtractedMobModel model) {
        return model.parts().stream().collect(java.util.stream.Collectors.toMap(ExtractedMobModel.ExtractedPart::name, part -> part));
    }

    private static boolean sameSkeleton(ExtractedMobModel actual, ExtractedMobModel expected) {
        var actualParts = byName(actual); var expectedParts = byName(expected);
        if (!actualParts.keySet().equals(expectedParts.keySet())) return false;
        for (var entry : expectedParts.entrySet()) {
            var a = actualParts.get(entry.getKey()); var e = entry.getValue();
            if (a.quads().size() < e.quads().size()) return false;
            var base = new ExtractedMobModel.ExtractedPart(a.name(), a.parentName(), a.role(), a.attachment(),
                    a.pose(), a.boxes(), a.quads().subList(0, e.quads().size()));
            if (!base.equals(e)) return false;
        }
        return true;
    }

    private static Map<String, Long> eyeUVs(List<ExtractedMobModel.TexturedQuad> quads) {
        return quads.stream().flatMap(quad -> quad.vertices().stream()).map(vertex ->
                Math.round(vertex.u() * 10000) + ":" + Math.round(vertex.v() * 10000))
                .collect(java.util.stream.Collectors.groupingBy(java.util.function.Function.identity(), java.util.stream.Collectors.counting()));
    }

    private static void collect(ModelPart part, Set<ModelPart> result) throws Exception {
        if (part == null || !result.add(part)) return;
        for (Object child : ((Map<?, ?>) read(part, "children")).values()) collect((ModelPart) child, result);
    }

    private static Object read(ModelPart part, String name) {
        try { Field field = ModelPart.class.getDeclaredField(name); field.setAccessible(true); return field.get(part); }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
    }

    private record Snapshot(Object cubes, Object children, net.minecraft.client.model.geom.PartPose initial,
                            float x, float y, float z, float xRot, float yRot, float zRot,
                            float xScale, float yScale, float zScale, boolean visible, boolean skip, int variant) {
        Snapshot(ModelPart part) { this(read(part, "cubes"), read(part, "children"), part.getInitialPose(), part.x, part.y, part.z,
                part.xRot, part.yRot, part.zRot, part.xScale, part.yScale, part.zScale, part.visible, part.skipDraw,
                part instanceof EMFModelPartWithState emf ? emf.currentModelVariant : -1); }
        boolean same(ModelPart part) { return equals(new Snapshot(part)); }
    }

    private static void screenshot(String name) throws Exception {
        Class<?> screenshots = Class.forName("net.minecraft.client.Screenshot");
        Method capture = Arrays.stream(screenshots.getMethods()).filter(method -> method.getName().equals("takeScreenshot") && method.getParameterCount() == 1).findFirst().orElseThrow();
        Object image = capture.invoke(null, Minecraft.getInstance().getMainRenderTarget());
        try { image.getClass().getMethod("writeToFile", File.class).invoke(image, new File(Minecraft.getInstance().gameDirectory, name)); }
        finally { image.getClass().getMethod("close").invoke(image); }
    }

    private static void require(boolean success, String message) { checks++; if (!success) throw new AssertionError(message); }

    private static final class EmptyLeafModel extends EntityModel<Zombie> {
        final ModelPart body = LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 64).bakeRoot().getChild("body");
        final ModelPart empty = new ModelPart(List.of(), Map.of());
        public void setupAnim(Zombie entity, float a, float b, float c, float d, float e) {}
        public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { body.render(pose, vertices, light, overlay, color); }
    }
}
