// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.compat;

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
    private static final Map<String, String> MODS = Map.ofEntries(
            Map.entry("client.wakes", "wakes"),
            Map.entry("client.worldplaytime", "worldplaytime"),
            Map.entry("client.tacz", "tacz"),
            Map.entry("client.appleskin", "appleskin"),
            Map.entry("client.coroutil", "coroutil"),
            Map.entry("client.curios", "curios"),
            Map.entry("client.forgeendertech", "forgeendertech"),
            Map.entry("client.createcardboardthings", "createcardboardthings"),
            Map.entry("client.particular", "particular"),
            Map.entry("client.alivecombat", "alivecombat"),
            Map.entry("client.subtleeffects", "subtle_effects"),
            Map.entry("client.replaymod", "reforgedplaymod"),
            Map.entry("client.afkcinematic", "ji_afk_cinematic"),
            Map.entry("client.garnished", "creategarnished"),
            Map.entry("ftbessentials", "ftbessentials"),
            Map.entry("client.sodiumdynamiclights", "sodiumdynamiclights"),
            Map.entry("client.ragdoll", "sable_player_ragdoll"),
            Map.entry("client.panorama", "lastworldpanorama"),
            Map.entry("client.iris", "iris"),
            Map.entry("ccmodern", "cc_modern"),
            Map.entry("simulatedcoasters", "simulatedcoasters"));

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
        boolean sizedFluids = usesSizedFluidIngredients();
        publishFlag("zinzincfix.compat.createSizedFluids", loaded("powerfuljs") && sizedFluids);
        publishFlag("zinzincfix.compat.kubejsCreateCodecs", loaded("kubejs_create") && sizedFluids);
        publishFlag("zinzincfix.compat.abstractStove", usesAbstractStove());
        publishFlag("zinzincfix.compat.legacyCoasterScan", usesLegacyCoasterScan());
        publishFlag("zinzincfix.compat.modernEmfRagdoll", usesModernEmfRagdollState());
        publishFlag("zinzincfix.compat.sodiumQuadRename", usesSodiumQuadRename());
        publishFlag("zinzincfix.compat.createBetterFpsWriter", usesRenamedVertexWriter());
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!mixinClassName.startsWith(MIXIN_ROOT)) return false;
        String relative = mixinClassName.substring(MIXIN_ROOT.length());
        if (relative.startsWith("createfood.")) {
            return loaded("createfood")
                    && LoadingModList.get().getModFileById("createfood").versionString().equals("3.1.0");
        }
        if (relative.startsWith("client.oreganized.")) {
            if (!loaded("oreganized")) return false;
            return switch (relative) {
                case "client.oreganized.FancyWorldAnimationsMixin" -> loaded("fwa");
                case "client.oreganized.TouchNMotionLeadContactMixin",
                     "client.oreganized.TouchNMotionLeadDoorMixin",
                     "client.oreganized.TouchNMotionLeadReachMixin" -> loaded("touch_n_motion");
                case "client.oreganized.OreganizedPushingRendererMixin" -> loaded("oreganized_plumbum");
                default -> false;
            };
        }
        if (relative.startsWith("client.ragdoll.Emf"))
            return Boolean.getBoolean("zinzincfix.compat.modernEmfRagdoll");
        if (relative.equals("client.enhancedvisuals.RainHandlerMixin"))
            return loaded("enhancedvisuals") && usesSableRainHeight();
        if (relative.equals("client.seamless.OnLeaveHelperMixin"))
            return loaded("seamless_loading_screen") && loaded("lastworldpanorama");
        if (relative.startsWith("client.enhancedvisuals."))
            return loaded("enhancedvisuals") && loaded("reforgedplaymod");
        if (relative.equals("farmersdelight.AbstractStoveAccessor"))
            return Boolean.getBoolean("zinzincfix.compat.abstractStove");
        if (relative.equals("simulatedcoasters.CoasterCartPlotScanMixin"))
            return Boolean.getBoolean("zinzincfix.compat.legacyCoasterScan");
        int separator = relative.lastIndexOf('.');
        if (separator < 0) return false;
        String modId = MODS.get(relative.substring(0, separator));
        return modId != null && loaded(modId);
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
