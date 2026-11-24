// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.ftbessentials;

import com.zinzinc.chorefix.compat.FtbKitWorldAccess;
import com.zinzinc.chorefix.compat.FtbSharedKits;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbessentials.util.FTBEWorldData", remap = false)
public abstract class FTBEWorldDataMixin implements FtbKitWorldAccess {
    @Shadow @Final private MinecraftServer server;
    @Unique private boolean zinzincfix$loadedKitData;

    @Override public MinecraftServer zinzincfix$kitServer() { return server; }

    @Inject(method = "load", at = @At("HEAD"))
    private void zinzincfix$beginLoad(CallbackInfo ci) { zinzincfix$loadedKitData = false; }

    @Inject(method = "loadNBT", at = @At("RETURN"))
    private void zinzincfix$loadedKits(CallbackInfo ci) { zinzincfix$loadedKitData = true; }

    @Inject(method = "load", at = @At("RETURN"))
    private void zinzincfix$loadKitsInNewWorld(CallbackInfo ci) {
        // Native FTB skips KitManager.load when a new world has no data.snbt.
        if (!zinzincfix$loadedKitData) FtbSharedKits.loadEmpty(server);
    }
}
