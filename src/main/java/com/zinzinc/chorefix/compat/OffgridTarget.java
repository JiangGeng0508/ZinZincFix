// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.compat;

import dev.tazer.offgrid.world.Cells;
import dev.tazer.offgrid.world.Offsets;
import dev.tazer.offgrid.world.Overlay;
import dev.tazer.offgrid.world.OverlayContext;
import dev.tazer.offgrid.world.OverlayHitResult;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A block position alone does not identify an Offgrid interaction target. */
public record OffgridTarget(Level level, BlockPos pos, Overlay overlay, Block block) {
    private static final ThreadLocal<OffgridTarget> CURRENT = new ThreadLocal<>();
    public OffgridTarget { pos = pos.immutable(); }
    public static OffgridTarget current() { return CURRENT.get(); }

    public static OffgridTarget at(Level level, BlockPos pos) {
        var frame = OverlayContext.at(level, pos);
        Overlay overlay = frame == null ? null : frame.getOverlay();
        return new OffgridTarget(level, pos, overlay,
                overlay == null ? Cells.realState(level, pos).getBlock() : overlay.getState().getBlock());
    }

    public static OffgridTarget hit(Level level, HitResult result) {
        if (!(result instanceof net.minecraft.world.phys.BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return null;
        if (hit instanceof OverlayHitResult layerHit) {
            Overlay overlay = Cells.find(level, hit.getBlockPos(), layerHit.getOverlayId());
            return overlay == null ? null : new OffgridTarget(level, hit.getBlockPos(), overlay, overlay.getState().getBlock());
        }
        return new OffgridTarget(level, hit.getBlockPos(), null, Cells.realState(level, hit.getBlockPos()).getBlock());
    }

    public Overlay liveOverlay() {
        return overlay == null ? null : Cells.find(level, pos, overlay.getId());
    }

    public boolean valid() {
        Overlay live = liveOverlay();
        return overlay == null ? Cells.realState(level, pos).is(block) : live != null && live.getState().is(block);
    }

    public BlockState state() {
        Overlay live = liveOverlay();
        return overlay == null ? Cells.realState(level, pos)
                : live != null && live.getState().is(block) ? live.getState() : Blocks.AIR.defaultBlockState();
    }

    public Vec3 offset() {
        Overlay live = liveOverlay();
        Vec3 value = overlay == null ? Offsets.at(level, pos) : (live == null ? overlay : live).getOffset();
        return value == null ? Vec3.ZERO : value;
    }

    public boolean same(OffgridTarget other) {
        return other != null && level == other.level && pos.equals(other.pos) && block == other.block
                && (overlay == null ? other.overlay == null : other.overlay != null && overlay.getId() == other.overlay.getId());
    }

    public Scope enter() {
        OffgridTarget previous = CURRENT.get();
        CURRENT.set(this);
        Overlay live = liveOverlay();
        return new Scope(previous, OverlayContext.push(level, pos,
                live != null && live.getState().is(block) ? live : overlay));
    }

    public <T> T call(Supplier<T> action) {
        try (var ignored = enter()) { return action.get(); }
    }

    public void run(Runnable action) {
        try (var ignored = enter()) { action.run(); }
    }

    public static <T> T call(OffgridTarget target, Supplier<T> action) {
        return target == null ? action.get() : target.call(action);
    }

    public static void run(OffgridTarget target, Runnable action) {
        if (target == null) action.run(); else target.run(action);
    }

    public record Scope(OffgridTarget previous, OverlayContext.Frame frame) implements AutoCloseable {
        @Override public void close() {
            OverlayContext.pop(frame);
            if (previous == null) CURRENT.remove(); else CURRENT.set(previous);
        }
    }
}
