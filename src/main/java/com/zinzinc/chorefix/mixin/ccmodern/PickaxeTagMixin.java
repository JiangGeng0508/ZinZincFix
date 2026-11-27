// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.ccmodern;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagLoader;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TagLoader.class)
abstract class PickaxeTagMixin {
    @Unique
    private static final Set<ResourceLocation> ZINZINCFIX_WALL_TERMINALS = Set.of(
            ResourceLocation.fromNamespaceAndPath("cc_modern", "wall_terminal"),
            ResourceLocation.fromNamespaceAndPath("cc_modern", "wall_terminal_advanced"));

    @Shadow @Final private String directory;

    @Inject(method = "load", at = @At("RETURN"))
    private void zinzincfix$makeWallTerminalsOptional(ResourceManager resources,
            CallbackInfoReturnable<Map<ResourceLocation, List<TagLoader.EntryWithSource>>> callback) {
        if (!directory.equals("tags/block")) return;
        List<TagLoader.EntryWithSource> entries = callback.getReturnValue().get(BlockTags.MINEABLE_WITH_PICKAXE.location());
        if (entries == null) return;

        // CC: Modern only registers these blocks when CC: Terminals is installed.
        entries.replaceAll(entry -> {
            TagEntry value = entry.entry();
            if (entry.source().equals("mod/cc_modern") && !entry.remove()
                    && value.isRequired() && !value.isTag() && ZINZINCFIX_WALL_TERMINALS.contains(value.getId())) {
                return new TagLoader.EntryWithSource(TagEntry.optionalElement(value.getId()), entry.source());
            }
            return entry;
        });
    }
}
