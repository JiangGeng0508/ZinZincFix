// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import com.zinzinc.chorefix.compat.OffgridTarget;
import dev.tazer.offgrid.world.Cell;
import dev.tazer.offgrid.world.Overlay;
import dev.tazer.offgrid.world.OverlayContext;
import fr.madu59.fwa.Animations;
import fr.madu59.fwa.FancyWorldAnimationsClient;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps FWA's native animation implementation, with one storage per layer. */
public final class OffgridFwaCompat {
    private static final ConcurrentHashMap<Key, Layer> LAYERS = new ConcurrentHashMap<>();
    private static volatile Level world;
    private OffgridFwaCompat() {}
    private record Key(Level level, BlockPos pos, int id) {}
    private static final class Layer {
        volatile OffgridTarget target;
        final ConcurrentHashMap<Long, Animations.Bucket> storage = new ConcurrentHashMap<>();
        Layer(OffgridTarget target) { this.target = target; }
    }

    public static OffgridTarget current() {
        OffgridTarget target = OffgridTarget.current();
        if (target != null) return target;
        var frame = OverlayContext.current();
        return frame == null ? null : OffgridTarget.at(frame.getLevel(), frame.getHost());
    }

    public static ConcurrentHashMap<Long, Animations.Bucket> storage(ConcurrentHashMap<Long, Animations.Bucket> original) {
        OffgridTarget target = current();
        if (target == null || target.overlay() == null || target.level() != world) return original;
        return LAYERS.computeIfAbsent(new Key(target.level(), target.pos(), target.overlay().getId()), key -> new Layer(target)).storage;
    }

    public static Map<Integer, BlockState> snapshot(Cell cell) {
        Map<Integer, BlockState> states = new HashMap<>();
        if (cell != null) for (Overlay overlay : cell.overlays()) states.put(overlay.getId(), overlay.getState());
        return states;
    }

    public static void updated(ClientLevel level, BlockPos pos, Map<Integer, BlockState> before, Cell after) {
        resetWorld(level);
        LAYERS.keySet().removeIf(key -> key.level == level && key.pos.equals(pos) && after.find(key.id) == null);
        for (Overlay overlay : after.overlays()) {
            BlockState old = before.getOrDefault(overlay.getId(), Blocks.AIR.defaultBlockState());
            BlockState state = overlay.getState();
            if (old == state) continue;
            if (FancyWorldAnimationsClient.typeOf(old) == FancyWorldAnimationsClient.Type.USELESS
                    && FancyWorldAnimationsClient.typeOf(state) == FancyWorldAnimationsClient.Type.USELESS) continue;
            var target = new OffgridTarget(level, pos, overlay, state.getBlock());
            Key key = new Key(level, pos.immutable(), overlay.getId());
            Layer layer = LAYERS.computeIfAbsent(key, ignored -> new Layer(target));
            if (!layer.target.same(target)) layer.storage.clear();
            layer.target = target;
            target.run(() -> FancyWorldAnimationsClient.onBlockUpdate(pos, old, state, false));
        }
    }

    public static void renderLayers(Level level, Runnable render) {
        resetWorld(level);
        if (level == null) return;
        for (var entry : List.copyOf(LAYERS.entrySet())) {
            Layer layer = entry.getValue();
            if (layer.target.level() != level || !level.hasChunkAt(layer.target.pos()) || !layer.target.valid()) {
                LAYERS.remove(entry.getKey(), layer);
                continue;
            }
            layer.target.run(render);
            if (layer.storage.isEmpty()) LAYERS.remove(entry.getKey(), layer);
        }
    }

    private static void resetWorld(Level level) {
        if (world != level) { LAYERS.clear(); world = level; }
    }

    public static void unload(Level level) {
        if (world == level) { LAYERS.clear(); world = null; }
    }

    public static void clearModels() {
        for (Layer layer : LAYERS.values()) for (Animations.Bucket bucket : layer.storage.values())
            for (var animation : bucket.values()) animation.clearModelCache();
    }
}
