// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.compat;

import com.zinzinc.chorefix.config.ActivePatches;
import com.zinzinc.chorefix.config.Patch;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.io.IOException;
import java.nio.file.Files;
import java.util.regex.Pattern;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class OptionalModMixinPlugin implements IMixinConfigPlugin {
    private static final String MIXIN_ROOT = "com.zinzinc.chorefix.mixin.";
    private record Rule(Patch patch, String... mods) {
        boolean applies() {
            if (!ActivePatches.enabled(patch)) return false;
            for (String mod : mods) if (!loaded(mod)) return false;
            return true;
        }
    }

    private static final Map<String, Rule> RULES = Map.ofEntries(
            Map.entry("offgrid", new Rule(Patch.OFFGRID_DELIGHT, "offgrid", "diegesis", "handson_delight")),
            Map.entry("client.offgriddelight", new Rule(Patch.OFFGRID_DELIGHT, "offgrid", "diegesis", "handson_delight")),
            Map.entry("client.offgridtouch", new Rule(Patch.OFFGRID_TOUCH, "offgrid", "touch_n_motion")),
            Map.entry("client.offgridfwa", new Rule(Patch.OFFGRID_FWA, "offgrid", "fwa")),
            Map.entry("client.wakes", new Rule(Patch.WAKES, "wakes")),
            Map.entry("client.worldplaytime", new Rule(Patch.WORLD_PLAY_TIME, "worldplaytime")),
            Map.entry("client.tacz", new Rule(Patch.TACZ, "tacz")),
            Map.entry("client.appleskin", new Rule(Patch.APPLESKIN, "appleskin")),
            Map.entry("client.coroutil", new Rule(Patch.COROUTIL, "coroutil")),
            Map.entry("client.curios", new Rule(Patch.CURIOS, "curios")),
            Map.entry("client.forgeendertech", new Rule(Patch.FORGEENDERTECH, "forgeendertech")),
            Map.entry("client.createcardboardthings", new Rule(Patch.CARDBOARD, "createcardboardthings")),
            Map.entry("client.particular", new Rule(Patch.PARTICULAR, "particular")),
            Map.entry("client.alivecombat", new Rule(Patch.ALIVE_COMBAT, "alivecombat")),
            Map.entry("client.subtleeffects.FireflyManagerMixin", new Rule(Patch.FIREFLIES, "subtle_effects")),
            Map.entry("client.subtleeffects.BiomeEffectsManagerMixin", new Rule(Patch.BIOME_EFFECTS, "subtle_effects")),
            Map.entry("client.replaymod", new Rule(Patch.REPLAY_RECOVERY, "reforgedplaymod")),
            Map.entry("client.replaylayers", new Rule(Patch.REPLAY_GUI_LAYERS, "reforgedplaymod")),
            Map.entry("client.replaymod.GuiRecordingControlsMixin", new Rule(Patch.REPLAY_PAUSE_BUTTONS, "reforgedplaymod")),
            Map.entry("client.replaymod.ScreenWidgetAccessor", new Rule(Patch.REPLAY_PAUSE_BUTTONS, "reforgedplaymod")),
            Map.entry("client.afkcinematic", new Rule(Patch.AFK_REPLAY, "ji_afk_cinematic")),
            Map.entry("client.garnished", new Rule(Patch.GARNISHED_FACES, "creategarnished")),
            Map.entry("ftbessentials", new Rule(Patch.SHARED_KITS, "ftbessentials")),
            Map.entry("client.sodiumdynamiclights", new Rule(Patch.SODIUM_DYNAMIC_LIGHTS, "sodiumdynamiclights")),
            Map.entry("client.ragdoll", new Rule(Patch.RAGDOLL_EMF, "sable_player_ragdoll")),
            Map.entry("client.ragdoll.MobRagdollPlaceholderMixin", new Rule(Patch.RAGDOLL_PLACEHOLDER, "sable_player_ragdoll")),
            Map.entry("client.panorama", new Rule(Patch.PANORAMA_TARGET, "lastworldpanorama")),
            Map.entry("client.parcool", new Rule(Patch.CARRY_ON_PARKOUR, "carryon", "emf_compat_carry_on", "parcool")),
            Map.entry("client.parcool.ItemInHandRendererMixin", new Rule(Patch.PARCOOL_FIRST_PERSON_HANDS, "parcool")),
            Map.entry("client.parcool.FirstPersonHandsMixin", new Rule(Patch.PARCOOL_FIRST_PERSON_HANDS, "parcool")),
            Map.entry("client.parcool.EntityGroundAccessor", new Rule(Patch.PARCOOL_GROUNDED_FAST_RUN, "parcool")),
            Map.entry("client.parcool.FastRunMixin", new Rule(Patch.PARCOOL_GROUNDED_FAST_RUN, "parcool")),
            Map.entry("client.parcool.FastRunningAnimatorMixin", new Rule(Patch.PARCOOL_GROUNDED_FAST_RUN, "parcool")),
            Map.entry("client.parcool.RollAnimatorMixin", new Rule(Patch.PARCOOL_SIDE_ROLL_CAMERA, "parcool")),
            Map.entry("client.parcool.ParCoolPoseMixin", new Rule(Patch.PARCOOL_GROUND_POSES, "parcool", "emf_compat_parcool")),
            Map.entry("client.multimine", new Rule(Patch.MULTI_MINE, "multimine")),
            Map.entry("client.pipesnphysics", new Rule(Patch.PIPE_FLUID_RENDERING, "pipesnphysics")),
            Map.entry("pipesnphysics", new Rule(Patch.HOSE_PULLEY_REVERSAL, "pipesnphysics")),
            Map.entry("pipesnphysics.GraphCacheEntryMixin", new Rule(Patch.PIPE_GRAPH_CACHE, "pipesnphysics")),
            Map.entry("flowingfluids", new Rule(Patch.FLOWING_HOSE_PULLEY, "create", "flowing_fluids")),
            Map.entry("flowingfluids.BoundaryColumnMixin", new Rule(Patch.FLOWING_HOSE_PULLEY, "create", "flowing_fluids", "pipesnphysics")),
            Map.entry("flowingfluids.PlugWaterFeatureMixin", new Rule(Patch.FLOWING_FLUIDS_NO_ENCLOSURE, "flowing_fluids")),
            Map.entry("dynamicwaters", new Rule(Patch.DYNAMIC_WATERS_SOURCES, "dynamicwaters")),
            Map.entry("dynamicwaters.ModernBetaGenerationMixin", new Rule(Patch.DYNAMIC_WATERS_SOURCES, "dynamicwaters", "moderner_beta")),
            Map.entry("client.iris", new Rule(Patch.IRIS_RAGDOLL, "iris")),
            Map.entry("ccmodern", new Rule(Patch.CC_MODERN_PICKAXE, "cc_modern")),
            Map.entry("simulatedcoasters", new Rule(Patch.COASTER_SCAN, "simulatedcoasters")),
            Map.entry("createfood", new Rule(Patch.CREATE_FOOD_PLACEMENT, "createfood")),
            Map.entry("client.oreganized", new Rule(Patch.LEAD_TOUCH_MOTION, "oreganized", "touch_n_motion")),
            Map.entry("client.oreganized.FancyWorldAnimationsMixin", new Rule(Patch.LEAD_BLOCK_ANIMATION, "oreganized", "fwa")),
            Map.entry("client.oreganized.OreganizedPushingRendererMixin", new Rule(Patch.LEAD_PUSH_HANDS, "oreganized", "oreganized_plumbum")),
            Map.entry("client.enhancedvisuals.RainHandlerMixin", new Rule(Patch.RAIN_SHELTER, "enhancedvisuals", "sable")),
            Map.entry("client.enhancedvisuals.ExplosionHandlerMixin", new Rule(Patch.REPLAY_WIND, "enhancedvisuals", "reforgedplaymod")),
            Map.entry("client.seamless", new Rule(Patch.SEAMLESS_EXIT, "seamless_loading_screen", "lastworldpanorama")),
            Map.entry("farmersdelight", new Rule(Patch.POWERFUL_STOVE, "farmersdelight", "powerfuljs")),
            Map.entry("lifecycle", new Rule(Patch.LOADING_EVENTS)),
            Map.entry("lifecycle.MinecraftMixin", new Rule(Patch.RESOURCE_RECOVERY)));

    private static boolean loaded(String modId) {
        var mods = LoadingModList.get();
        return mods != null && mods.getModFileById(modId) != null;
    }

    private static void publishFlag(String key, boolean enabled) {
        System.setProperty(key, Boolean.toString(enabled));
        // Coremods 7.0.3 resolves coremod.<key> to a second property name.
        System.setProperty("coremod." + key, key);
    }

    private static boolean usesSizedFluidIngredients() {
        if (!loaded("create")) return false;
        // Inspect the discovered file without loading Create classes during Mixin preparation.
        var file = LoadingModList.get().getModFileById("create").getFile();
        var path = file.findResource("com/simibubi/create/content/fluids/transfer/FillingRecipe.class");
        try (var input = Files.newInputStream(path)) {
            var node = new ClassNode();
            new ClassReader(input).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node.methods.stream().anyMatch(method -> method.name.equals("getRequiredFluid")
                    && method.desc.equals("()Lnet/neoforged/neoforge/fluids/crafting/SizedFluidIngredient;"));
        } catch (IOException e) {
            throw new IllegalStateException("ZinZincFix could not inspect Create's filling recipe API", e);
        }
    }

    private static boolean usesAbstractStove() {
        if (!loaded("farmersdelight") || !loaded("powerfuljs")) return false;
        var file = LoadingModList.get().getModFileById("farmersdelight").getFile();
        var path = file.findResource("vectorwing/farmersdelight/common/block/entity/StoveBlockEntity.class");
        try (var input = Files.newInputStream(path)) {
            var node = new ClassNode();
            new ClassReader(input).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return "vectorwing/farmersdelight/common/block/entity/AbstractStoveBlockEntity".equals(node.superName);
        } catch (IOException e) {
            throw new IllegalStateException("ZinZincFix could not inspect Farmer's Delight's stove API", e);
        }
    }

    private static boolean usesModernEmfRagdollState() {
        if (!loaded("sable_player_ragdoll") || !loaded("entity_model_features")) return false;
        var file = LoadingModList.get().getModFileById("entity_model_features").getFile();
        try {
            var stateful = new ClassNode();
            try (var input = Files.newInputStream(file.findResource("traben/entity_model_features/models/parts/EMFModelPartWithState.class"))) {
                new ClassReader(input).accept(stateful, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            }
            if (stateful.fields.stream().anyMatch(field -> field.name.equals("startOfRenderRunnable"))) return false;
            var root = new ClassNode();
            try (var input = Files.newInputStream(file.findResource("traben/entity_model_features/models/parts/EMFModelPartRoot.class"))) {
                new ClassReader(input).accept(root, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            }
            return root.methods.stream().anyMatch(method -> method.name.equals("oneTimeRunnable") && method.desc.equals("()V"))
                    && root.methods.stream().anyMatch(method -> method.name.equals("getAllVanillaPartsEMF") && method.desc.equals("()Ljava/util/Collection;"))
                    && root.methods.stream().anyMatch(method -> method.name.equals("doVariantCheck") && method.desc.equals("(Ltraben/entity_model_features/models/animation/state/EMFEntityRenderState;)V"))
                    && root.fields.stream().anyMatch(field -> field.name.equals("animation") && field.desc.equals("Ljava/lang/Runnable;"));
        } catch (IOException failure) {
            org.slf4j.LoggerFactory.getLogger(OptionalModMixinPlugin.class)
                    .warn("Could not inspect EMF's ragdoll state API; skipping compatibility scope", failure);
            return false;
        }
    }

    private static boolean usesSodiumQuadRename() {
        if (!loaded("sodium")) return false;
        // Sodium 0.8.14 prefixes ModelQuadView's interface methods with
        // "sodium$". Inspect the discovered file first so the bridge follows
        // the actual API even when Sodium is nested in another mod's jar.
        var info = LoadingModList.get().getModFileById("sodium");
        var path = info.getFile().findResource("net/caffeinemc/mods/sodium/client/model/quad/ModelQuadView.class");
        if (Files.isRegularFile(path)) {
            try (var input = Files.newInputStream(path)) {
                var node = new ClassNode();
                new ClassReader(input).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                return node.methods.stream().anyMatch(method -> method.name.equals("sodium$getTexV")
                        && method.desc.equals("(I)F"));
            } catch (IOException failure) {
                org.slf4j.LoggerFactory.getLogger(OptionalModMixinPlugin.class)
                        .warn("ZinZincFix could not inspect Sodium's quad API; using its version as a fallback", failure);
            }
        }
        String version = info.versionString();
        var matcher = Pattern.compile("(\\d+)\\.(\\d+)\\.(\\d+)").matcher(version);
        if (!matcher.find()) {
            org.slf4j.LoggerFactory.getLogger(OptionalModMixinPlugin.class)
                    .warn("ZinZincFix could not determine Sodium's quad API version '{}'; skipping the Veil bridge", version);
            return false;
        }
        int major = Integer.parseInt(matcher.group(1));
        int minor = Integer.parseInt(matcher.group(2));
        int patch = Integer.parseInt(matcher.group(3));
        return major > 0 || minor > 8 || (minor == 8 && patch >= 14);
    }

    private static boolean usesRenamedVertexWriter() {
        if (!loaded("createbetterfps") || !loaded("sodium")) return false;
        var file = LoadingModList.get().getModFileById("sodium").getFile();
        var path = file.findResource("net/caffeinemc/mods/sodium/api/vertex/buffer/VertexBufferWriter.class");
        if (!Files.isRegularFile(path)) return false;
        try (var input = Files.newInputStream(path)) {
            var node = new ClassNode();
            new ClassReader(input).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            String desc = "(Lorg/lwjgl/system/MemoryStack;JILcom/mojang/blaze3d/vertex/VertexFormat;)V";
            return node.methods.stream().noneMatch(m -> m.name.equals("push") && m.desc.equals(desc))
                    && node.methods.stream().anyMatch(m -> m.name.equals("sodium$push") && m.desc.equals(desc));
        } catch (IOException failure) {
            org.slf4j.LoggerFactory.getLogger(OptionalModMixinPlugin.class)
                    .warn("Could not inspect Sodium's vertex writer API", failure);
            return false;
        }
    }

    private static boolean usesSableRainHeight() {
        if (!loaded("sable")) return false;
        // The bridge calls Sable's own transformed height method. Do not
        // enable it for versions that no longer provide that implementation.
        var file = LoadingModList.get().getModFileById("sable").getFile();
        try (var input = Files.newInputStream(file.findResource("dev/ryanhcode/sable/mixin/stop_rain/LevelRenderMixin.class"))) {
            var node = new ClassNode();
            new ClassReader(input).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node.methods.stream().anyMatch(method -> method.name.equals("sable$getSubLevelHeight")
                    && method.desc.equals("(Lnet/minecraft/world/level/Level;III)I")
                    && (method.access & Opcodes.ACC_STATIC) != 0);
        } catch (IOException failure) {
            org.slf4j.LoggerFactory.getLogger(OptionalModMixinPlugin.class)
                    .warn("Could not inspect Sable's rain column API; skipping EnhancedVisuals rain compatibility", failure);
            return false;
        }
    }

    private static boolean usesLegacyCoasterScan() {
        if (!loaded("simulatedcoasters")) return false;
        var file = LoadingModList.get().getModFileById("simulatedcoasters").getFile();
        var path = file.findResource("dev/silvergold/simulatedcoasters/track/cart/CoasterCartPlotScan.class");
        if (!Files.isRegularFile(path)) return false;
        try (var input = Files.newInputStream(path)) {
            var node = new ClassNode();
            new ClassReader(input).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            String arguments = "(Ldev/ryanhcode/sable/sublevel/plot/LevelPlot;Lnet/minecraft/world/level/block/Block;";
            String result = ")Ldev/silvergold/simulatedcoasters/track/cart/CoasterCartPlotScan$BearingScanResult;";
            int compatibleMethods = 0;
            for (var method : node.methods) {
                if (!method.name.equals("scanBearingCells") && !method.name.equals("forEachBearingWorldCell")) continue;
                boolean scan = method.name.equals("scanBearingCells") && method.desc.equals(arguments + result);
                boolean visit = method.name.equals("forEachBearingWorldCell")
                        && method.desc.equals(arguments + "Ljava/util/function/Consumer;)V");
                if ((!scan && !visit) || (method.access & Opcodes.ACC_STATIC) == 0) return false;
                int airChecks = 0;
                for (var instruction : method.instructions) {
                    if (!(instruction instanceof MethodInsnNode call)
                            || !call.owner.equals("net/minecraft/world/level/chunk/LevelChunkSection")) continue;
                    // 0.1.6 already filters palettes in a shared skipSection()
                    // helper. Only optimize the two old, direct scan call sites.
                    if (call.name.equals("maybeHas")) return false;
                    if (call.name.equals("hasOnlyAir") && call.desc.equals("()Z")) airChecks++;
                }
                if (airChecks != 1) return false;
                compatibleMethods++;
            }
            return compatibleMethods == 2;
        } catch (IOException e) {
            // Optional optimization: unreadable/unsupported scanners must not
            // be forced through an injection requiring the old implementation.
            org.slf4j.LoggerFactory.getLogger(OptionalModMixinPlugin.class)
                    .warn("ZinZincFix could not inspect Simulated Coasters; skipping legacy scan optimization", e);
            return false;
        }
    }

    private static boolean usesRetryingVoxyRequests() {
        if (!loaded("voxy")) return false;
        var info = LoadingModList.get().getModFileById("voxy");
        if (info.getMods().stream().noneMatch(mod -> mod.getModId().equals("voxy")
                && mod.getVersion().toString().equals("0.2.20-beta+neoforge"))) return false;
        // Dropped readbacks must be retried by the actual installed shader.
        // This fork shares a version number with other Voxy builds.
        var path = info.getFile().findResource("assets/voxy/shaders/lod/hierarchical/traversal_dev.comp");
        try {
            String shader = Files.readString(path);
            return shader.contains("bool retryExpiredRequest = hasRequested(node) && requestAge >= 96u;")
                    && shader.contains("if (!hasRequested(node) || retryExpiredRequest)");
        } catch (IOException failure) {
            org.slf4j.LoggerFactory.getLogger(OptionalModMixinPlugin.class)
                    .warn("Could not inspect Voxy's request retry shader; skipping batch recovery", failure);
            return false;
        }
    }

    @Override
    public void onLoad(String mixinPackage) {
        // Coremod's Nashorn sandbox cannot access LoadingModList. Publish the
        // discovered IDs here, before Mixin prepares classes or transforms targets.
        // Transformers check these flags at execution time and default to inactive.
        for (String id : List.of("northstar", "spelunkery", "ponderer", "simulated",
                "create", "deployer", "fluidlogistics", "moonlight", "powerfuljs", "kubejs_create", "xaeroplus", "xaeroworldmap",
                "timescalelib", "entity_model_features", "touch_n_motion", "oreganized_plumbum",
                "veil", "sodium")) {
            String flag = "zinzincfix.mod." + id;
            publishFlag(flag, loaded(id));
        }
        for (Patch patch : List.of(Patch.NORTHSTAR_ICE, Patch.PONDER_SCALE, Patch.SIMULATED_PICKING,
                Patch.FACTORY_PANEL_PICK, Patch.CARTOGRAPHY_ICONS, Patch.XAERO_MAP_DRAG,
                Patch.TIME_SCALE_EMF, Patch.LEAD_TOUCH_MOTION)) {
            publishFlag("zinzincfix.disabled." + patch.path, !ActivePatches.enabled(patch));
        }
        boolean fluids = ActivePatches.enabled(Patch.POWERFUL_FLUIDS) && loaded("powerfuljs");
        boolean codecs = ActivePatches.enabled(Patch.KUBEJS_CREATE) && loaded("kubejs_create");
        boolean sizedFluids = (fluids || codecs) && usesSizedFluidIngredients();
        publishFlag("zinzincfix.compat.createSizedFluids", fluids && sizedFluids);
        publishFlag("zinzincfix.compat.kubejsCreateCodecs", codecs && sizedFluids);
        publishFlag("zinzincfix.compat.abstractStove", ActivePatches.enabled(Patch.POWERFUL_STOVE) && usesAbstractStove());
        publishFlag("zinzincfix.compat.legacyCoasterScan", ActivePatches.enabled(Patch.COASTER_SCAN) && usesLegacyCoasterScan());
        publishFlag("zinzincfix.compat.modernEmfRagdoll", ActivePatches.enabled(Patch.RAGDOLL_EMF) && usesModernEmfRagdollState());
        publishFlag("zinzincfix.compat.sodiumQuadRename", ActivePatches.enabled(Patch.VEIL_SODIUM) && usesSodiumQuadRename());
        publishFlag("zinzincfix.compat.createBetterFpsWriter", ActivePatches.enabled(Patch.HYDRAULIC_PRESS) && usesRenamedVertexWriter());
        publishFlag("zinzincfix.compat.voxyRequestBatches", ActivePatches.enabled(Patch.VOXY_REQUEST_BATCHES) && usesRetryingVoxyRequests());
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!mixinClassName.startsWith(MIXIN_ROOT)) return false;
        String relative = mixinClassName.substring(MIXIN_ROOT.length());
        if (relative.equals("dynamicwaters.ChunkSourceMixin")) return true;
        if (relative.equals("handsondelight.BoardLogicMixin"))
            return loaded("handson_delight")
                    && LoadingModList.get().getModFileById("handson_delight").versionString().equals("1.7.2");
        int separator = relative.lastIndexOf('.');
        if (separator < 0) return false;
        Rule rule = RULES.getOrDefault(relative, RULES.get(relative.substring(0, separator)));
        if (rule == null || !rule.applies()) return false;
        if (relative.startsWith("client.replaylayers."))
            return LoadingModList.get().getModFileById("reforgedplaymod").versionString().equals("0.3");
        if (relative.startsWith("offgrid.") || relative.startsWith("client.offgrid")) {
            if (!LoadingModList.get().getModFileById("offgrid").versionString().equals("1.0.7+1.21.1")) return false;
            if (relative.startsWith("offgrid.") || relative.startsWith("client.offgriddelight."))
                return LoadingModList.get().getModFileById("diegesis").versionString().equals("1.0.0-beta.19.4");
            if (relative.startsWith("client.offgridtouch."))
                return LoadingModList.get().getModFileById("touch_n_motion").versionString().equals("1.0.5");
            return LoadingModList.get().getModFileById("fwa").versionString().equals("1.3.10");
        }
        if (relative.startsWith("createfood."))
            return LoadingModList.get().getModFileById("createfood").versionString().equals("3.1.0");
        if (relative.equals("client.parcool.ParCoolPoseMixin"))
            return LoadingModList.get().getModFileById("parcool").versionString().startsWith("3.4.")
                    && LoadingModList.get().getModFileById("emf_compat_parcool").versionString().equals("1.0.1");
        if (relative.startsWith("client.parcool."))
            return LoadingModList.get().getModFileById("parcool").versionString().startsWith("3.4.");
        if (relative.startsWith("client.multimine."))
            return LoadingModList.get().getModFileById("multimine").versionString().equals("1.21.1.1NF");
        if (relative.startsWith("client.pipesnphysics.") || relative.startsWith("pipesnphysics."))
            return LoadingModList.get().getModFileById("pipesnphysics").versionString().equals("3.2.1");
        if (relative.startsWith("flowingfluids."))
            return LoadingModList.get().getModFileById("flowing_fluids").versionString().equals("1.0.8")
                    && (!relative.equals("flowingfluids.BoundaryColumnMixin")
                    || LoadingModList.get().getModFileById("pipesnphysics").versionString().equals("3.2.1"));
        if (relative.startsWith("dynamicwaters."))
            return LoadingModList.get().getModFileById("dynamicwaters").versionString().equals("14.1.0");
        if (relative.startsWith("client.ragdoll.Emf"))
            return Boolean.getBoolean("zinzincfix.compat.modernEmfRagdoll");
        return switch (relative) {
            case "client.enhancedvisuals.RainHandlerMixin" -> usesSableRainHeight();
            case "farmersdelight.AbstractStoveAccessor" -> Boolean.getBoolean("zinzincfix.compat.abstractStove");
            case "simulatedcoasters.CoasterCartPlotScanMixin" -> Boolean.getBoolean("zinzincfix.compat.legacyCoasterScan");
            default -> true;
        };
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        if (mixinClassName.equals(MIXIN_ROOT + "flowingfluids.HosePulleyMixin")) {
            FlowingHosePulleyCompat.patch(targetClass);
        } else if (mixinClassName.equals(MIXIN_ROOT + "dynamicwaters.RiverGenerationMixin")
                || mixinClassName.equals(MIXIN_ROOT + "dynamicwaters.ModernBetaGenerationMixin")) {
            DynamicWatersGeneration.patch(targetClass);
        }
    }
}
