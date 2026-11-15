package com.zinzinc.chorefix.compat;

import java.util.List;
import java.util.Map;
import java.util.Set;

import net.neoforged.fml.loading.LoadingModList;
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

    @Override
    public void onLoad(String mixinPackage) {
        // Coremod's Nashorn sandbox cannot access LoadingModList. Publish the
        // discovered IDs here, before Mixin prepares classes or transforms targets.
        // Transformers check these flags at execution time and default to inactive.
        for (String id : List.of("northstar", "spelunkery", "ponderer", "simulated",
                "create", "deployer", "fluidlogistics", "moonlight")) {
            String flag = "zinzincfix.mod." + id;
            System.setProperty(flag, Boolean.toString(loaded(id)));
            // Coremods 7.0.3 getSystemPropertyFlag resolves coremod.<key> to
            // another property name, then calls Boolean.getBoolean on that name.
            System.setProperty("coremod." + flag, flag);
        }
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!mixinClassName.startsWith(MIXIN_ROOT)) return false;
        String relative = mixinClassName.substring(MIXIN_ROOT.length());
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
