// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.compat;

import com.pockyl.diegesis.api.station.StationType;
import dev.tazer.offgrid.world.Cells;
import dev.tazer.offgrid.world.Overlay;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public interface OffgridStation {
    OffgridTarget zinzincfix$target();
    void zinzincfix$target(OffgridTarget target);

    static OffgridTarget target(Object station) {
        return station instanceof OffgridStation access ? access.zinzincfix$target() : null;
    }

    static OffgridTarget find(Level level, BlockPos pos, StationType type) {
        OffgridTarget selected = OffgridTarget.current();
        if (selected != null && selected.level() == level && selected.pos().equals(pos) && type.matches(selected.state())) return selected;
        OffgridTarget scoped = OffgridTarget.at(level, pos);
        if (type.matches(scoped.state())) return scoped;
        // StateSync has no layer ID. Do not guess between multiple matches.
        OffgridTarget found = null;
        for (Overlay overlay : Cells.overlays(level, pos)) {
            if (!type.matches(overlay.getState())) continue;
            if (found != null) return null;
            found = new OffgridTarget(level, pos, overlay, overlay.getState().getBlock());
        }
        return found;
    }
}
