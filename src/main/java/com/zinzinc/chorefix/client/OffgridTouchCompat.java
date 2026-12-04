// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.client;

import com.zinzinc.chorefix.compat.OffgridTarget;
import dev.tazer.offgrid.world.Cells;
import dev.tazer.offgrid.world.OverlayHitResult;
import dev.tazer.offgrid.world.OverlayShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.HitResult;

/** Lets TNM keep its own scan, IK, eligibility, timing and arbitration. */
public final class OffgridTouchCompat {
    // Do not retain a Level through a weak key's value: the level itself
    // contains the player and would keep both alive after disconnecting.
    private record Selection(BlockPos pos, int id, Block block) {}
    private static final Map<AbstractClientPlayer, Selection> LAST = new WeakHashMap<>();
    private OffgridTouchCompat() {}

    public static OffgridTarget target(Object context, boolean buttons) {
        try {
            Api api = Holder.API;
            var player = (AbstractClientPlayer) api.player.invoke(context);
            HitResult sight = (HitResult) api.sight.invoke(null, player, 3.0, 1.0F);
            // TNM's remote HandsState packet preserves the cell but not the
            // Offgrid layer ID. Recover it from that player's actual ray.
            if (sight instanceof net.minecraft.world.phys.BlockHitResult hit && !(hit instanceof OverlayHitResult)
                    && Cells.hasOverlays(player.level(), hit.getBlockPos())) {
                HitResult ray = player.pick(3.0, 1.0F, false);
                if (ray instanceof OverlayHitResult layer && layer.getBlockPos().equals(hit.getBlockPos())) sight = ray;
            }
            OffgridTarget target = OffgridTarget.hit(player.level(), sight);
            if (!buttons && (target == null || target.overlay() == null || !(target.block() instanceof DoorBlock)))
                target = nearbyDoor(api, player, target);
            if (buttons) {
                Selection selected = target == null ? null : new Selection(target.pos(),
                        target.overlay() == null ? -1 : target.overlay().getId(), target.block());
                if (!Objects.equals(selected, LAST.get(player))) {
                    Object state = api.fresh.invoke(api.states.get(null), player.getUUID());
                    if (state != null) {
                        api.scannedAt.setLong(state, 0L);
                        ((List<?>) api.nearby.get(state)).clear();
                        ((List<?>) api.powered.get(state)).clear();
                    }
                }
                if (selected == null) LAST.remove(player); else LAST.put(player, selected);
            }
            return target;
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not resolve Touch'n Motion's Offgrid contact", failure);
        }
    }

    private static OffgridTarget nearbyDoor(Api api, AbstractClientPlayer player, OffgridTarget fallback) throws ReflectiveOperationException {
        OffgridTarget best = fallback;
        double nearest = Double.MAX_VALUE;
        for (Object space : (Iterable<?>) api.around.invoke(null, player.level(), player.getBoundingBox().inflate(1.5))) {
            Vec3 local = (Vec3) api.tickToLocal.invoke(space, player.position());
            BlockPos feet = BlockPos.containing(local.x, local.y + 0.001, local.z);
            for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 0, 1))) {
                for (var overlay : Cells.overlays(player.level(), pos)) {
                    var state = overlay.getState();
                    if (!(state.getBlock() instanceof DoorBlock) || state.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) continue;
                    Vec3 centre = (Vec3) api.toWorld.invoke(space, OverlayShapes.centre(player.level(), pos, overlay));
                    double distance = centre.distanceToSqr(player.position().add(0, 1, 0));
                    if (distance < nearest) {
                        nearest = distance;
                        best = new OffgridTarget(player.level(), pos, overlay, state.getBlock());
                    }
                }
            }
        }
        return best;
    }

    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name); field.setAccessible(true); return field;
    }

    private static final class Holder { static final Api API = new Api(); }
    private static final class Api {
        final Method player, sight, fresh, around, tickToLocal, toWorld;
        final Field states, scannedAt, nearby, powered;
        Api() {
            try {
                player = Class.forName("strm.touchnmotion.interaction.InteractionContext").getMethod("player");
                sight = Class.forName("strm.touchnmotion.net.Inputs").getMethod("sight", AbstractClientPlayer.class, double.class, float.class);
                states = field(Class.forName("strm.touchnmotion.buttonpress.ButtonPress"), "STATES");
                fresh = states.getType().getMethod("fresh", java.util.UUID.class);
                around = Class.forName("strm.touchnmotion.interaction.SubLevels").getMethod("around", Level.class, AABB.class);
                Class<?> space = Class.forName("strm.touchnmotion.interaction.SubLevels$Space");
                tickToLocal = space.getMethod("tickToLocal", Vec3.class);
                toWorld = space.getMethod("toWorld", Vec3.class);
                Class<?> state = Class.forName("strm.touchnmotion.buttonpress.ButtonPress$State");
                scannedAt = field(state, "scannedAt");
                nearby = field(state, "nearby");
                powered = field(state, "powered");
            } catch (ReflectiveOperationException failure) { throw new ExceptionInInitializerError(failure); }
        }
    }
}
