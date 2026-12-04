// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.mixin.client.offgridfwa;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.zinzinc.chorefix.client.OffgridFwaCompat;
import dev.tazer.offgrid.network.CellData;
import dev.tazer.offgrid.world.Cell;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "dev.tazer.offgrid.client.ClientCells", remap = false)
public abstract class ClientCellsMixin {
    @WrapMethod(method = "rebuild")
    private static Cell zinzincfix$notifyLayerChanges(ClientLevel level, CellData data, Cell previous, Operation<Cell> original) {
        var before = OffgridFwaCompat.snapshot(previous);
        Cell rebuilt = original.call(level, data, previous);
        OffgridFwaCompat.updated(level, BlockPos.of(data.pos()), before, rebuilt);
        return rebuilt;
    }
}
