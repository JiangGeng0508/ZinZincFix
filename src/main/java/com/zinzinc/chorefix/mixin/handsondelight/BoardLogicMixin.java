// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.handsondelight;

import com.zinzinc.chorefix.ZinZincFix;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(targets = "com.pockyl.handson_delight.station.BoardLogic", remap = false)
abstract class BoardLogicMixin {
    @ModifyConstant(method = "chop", constant = @Constant(intValue = 16), allow = 1)
    private int zinzincfix$cuttingBatchSize(int original) {
        return ZinZincFix.cuttingBatchSize();
    }
}
