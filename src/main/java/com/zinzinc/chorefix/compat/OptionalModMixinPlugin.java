package com.zinzinc.chorefix.compat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.io.IOException;
import java.nio.file.Files;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class OptionalModMixinPlugin implements IMixinConfigPlugin {
    private static final String MIXIN_ROOT = "com.zinzinc.chorefix.mixin.";
    private static final Map<String, String> MODS = Map.ofEntries(
            Map.entry("client.wakes", "wakes"),
            Map.entry("client.tacz", "tacz"),
            Map.entry("client.appleskin", "appleskin"),
            Map.entry("client.coroutil", "coroutil"),
            Map.entry("client.curios", "curios"),
            Map.entry("client.forgeendertech", "forgeendertech"),
            Map.entry("client.createcardboardthings", "createcardboardthings"),
            Map.entry("client.particular", "particular"),
            Map.entry("client.alivecombat", "alivecombat"),
            Map.entry("client.subtleeffects", "subtle_effects"),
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
        if (!loaded("create") || !loaded("powerfuljs")) return false;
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

    @Override
    public void onLoad(String mixinPackage) {
        // Coremod's Nashorn sandbox cannot access LoadingModList. Publish the
        // discovered IDs here, before Mixin prepares classes or transforms targets.
        // Transformers check these flags at execution time and default to inactive.
        for (String id : List.of("northstar", "spelunkery", "ponderer", "simulated",
                "create", "deployer", "fluidlogistics", "moonlight", "powerfuljs")) {
            String flag = "zinzincfix.mod." + id;
            publishFlag(flag, loaded(id));
        }
        publishFlag("zinzincfix.compat.createSizedFluids", usesSizedFluidIngredients());
        publishFlag("zinzincfix.compat.abstractStove", usesAbstractStove());
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!mixinClassName.startsWith(MIXIN_ROOT)) return false;
        String relative = mixinClassName.substring(MIXIN_ROOT.length());
        if (relative.equals("farmersdelight.AbstractStoveAccessor"))
            return Boolean.getBoolean("zinzincfix.compat.abstractStove");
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
