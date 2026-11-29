// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.multimine;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "atomicstryker.multimine.client.MultiMineClient", remap = false)
abstract class MultiMineClientMixin {
    private static final int RENDER_ID_BASE = Integer.MIN_VALUE;

    @Shadow private BlockPos lastClickedBlock;
    @Shadow private float lastBlockCompletion;

    @Inject(method = "onClickBlockInstance", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$onlyTrackCurrentBlock(LeftClickBlock event, CallbackInfo callback) {
        var mc = Minecraft.getInstance();
        var mode = mc.gameMode;
        // START arrives before vanilla changes the target. Custom mining can also
        // post CLIENT_HOLD without advancing vanilla's target or progress.
        if (event.getAction() != LeftClickBlock.Action.CLIENT_HOLD || event.getEntity() != mc.player
                || event.getUseItem().isFalse() || mode == null) {
            callback.cancel();
            return;
        }
        var mining = (MiningProgressAccessor) mode;
        if (!event.getPos().equals(mining.zinzincfix$miningPos()) || mining.zinzincfix$getProgress() <= 0) {
            callback.cancel();
            return;
        }
        if (!event.getPos().equals(lastClickedBlock)) {
            lastClickedBlock = event.getPos().immutable();
            lastBlockCompletion = 0;
        }
    }

    @Inject(method = "destroyProgressFieldFound", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$haveProgressAccessor(CallbackInfoReturnable<Boolean> callback) {
        callback.setReturnValue(Minecraft.getInstance().gameMode != null);
    }

    @Inject(method = "getVanillaDestroyProgressValue", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$readProgress(CallbackInfoReturnable<Float> callback) {
        callback.setReturnValue(((MiningProgressAccessor) Minecraft.getInstance().gameMode).zinzincfix$getProgress());
    }

    @Inject(method = "setDestroyProgressValue", at = @At("HEAD"), cancellable = true)
    private void zinzincfix$restoreProgress(float progress, CallbackInfo callback) {
        ((MiningProgressAccessor) Minecraft.getInstance().gameMode).zinzincfix$setProgress(progress);
        callback.cancel();
    }

    @Redirect(
            method = {"updateLocalPartialBlock", "onServerSentPartialBlockDeleteCommand"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/ClientLevel;destroyBlockProgress(ILnet/minecraft/core/BlockPos;I)V"
            )
    )
    private void zinzincfix$separateRenderId(ClientLevel level, int id, BlockPos pos, int progress) {
        // MultiMine uses its array index as the crack-map id. Vanilla uses the
        // local player's entity id, so stopDestroyBlock can erase a cached crack
        // whenever those values happen to match. Keep MultiMine in a disjoint
        // negative range while preserving the same id for updates and removal.
        level.destroyBlockProgress(RENDER_ID_BASE + id, pos, progress);
    }
}
