// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.ftbessentials;

import com.zinzinc.chorefix.compat.FtbSharedKits;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbessentials.kit.KitManager", remap = false)
public abstract class KitManagerMixin {
    @ModifyVariable(method = "load", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private CompoundTag zinzincfix$loadShared(CompoundTag local) { return FtbSharedKits.merge(local); }

    @Inject(method = "addKit", at = @At("RETURN"))
    private void zinzincfix$persistKit(@Coerce Object kit, boolean overwrite, CallbackInfo ci) { FtbSharedKits.added(kit); }

    @Inject(method = "deleteKit", at = @At("RETURN"))
    private void zinzincfix$persistDeletion(String name, CallbackInfo ci) { FtbSharedKits.deleted(name); }
}
