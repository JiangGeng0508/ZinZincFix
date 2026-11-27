// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.ragdollsmoke;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class TestPlugin implements IMixinConfigPlugin {
    public void onLoad(String name) {}
    public String getRefMapperConfig() { return null; }
    public boolean shouldApplyMixin(String target, String name) {
        if (name.endsWith("EyeCubeMixin")) return Boolean.getBoolean("ragdollSmoke.eyeProbe");
        if (name.endsWith("MouthCubeMixin")) return Boolean.getBoolean("ragdollSmoke.mouthProbe");
        if (name.endsWith("BrowCubeMixin")) return Boolean.getBoolean("ragdollSmoke.browProbe");
        return name.endsWith("MinecraftFrameMixin") || !Boolean.getBoolean("ragdollSmoke.absent");
    }
    public void acceptTargets(Set<String> mine, Set<String> other) {}
    public List<String> getMixins() { return null; }
    public void preApply(String target, ClassNode node, String name, IMixinInfo info) {}
    public void postApply(String target, ClassNode node, String name, IMixinInfo info) {}
}
