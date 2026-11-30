// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.compat.pipesnphysics;

import de.devin.pipesnphysics.engine.FlowSolver;
import de.devin.pipesnphysics.engine.boundary.PulleyOutputMode;
import de.devin.pipesnphysics.engine.graph.Edge;
import de.devin.pipesnphysics.engine.graph.Graph;
import de.devin.pipesnphysics.engine.graph.Node;
import de.devin.pipesnphysics.engine.graph.PipeGeometry;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public record HosePulleyDirection(Level level, BlockPos intake, BlockPos discharge) {
    private static final ThreadLocal<HosePulleyDirection> CURRENT = new ThreadLocal<>();

    public static <T> T withPumpDirection(Level level, Graph graph, Supplier<T> action) {
        HosePulleyDirection previous = CURRENT.get();
        HosePulleyDirection direction = resolve(level, graph);
        if (previous == null && direction == null) return action.get();
        CURRENT.set(direction);
        try {
            return action.get();
        } finally {
            if (previous == null) CURRENT.remove();
            else CURRENT.set(previous);
        }
    }

    public static boolean isOutput(Level level, BlockPos pos, Supplier<Boolean> storedRole) {
        HosePulleyDirection direction = CURRENT.get();
        if (direction != null && direction.level == level) {
            if (direction.intake.equals(pos)) return false;
            if (direction.discharge.equals(pos)) return true;
        }
        return storedRole.get();
    }

    private static HosePulleyDirection resolve(Level level, Graph graph) {
        if (level.isClientSide() || graph.pumps().size() != 1 || graph.handlers().size() != 2) return null;
        for (Node handler : graph.handlers()) {
            if (!level.isLoaded(handler.pos()) || !(level.getBlockEntity(handler.pos()) instanceof PulleyOutputMode)) {
                return null;
            }
        }

        Node pump = graph.pumps().getFirst();
        var edges = graph.edgesOf(pump.index());
        if (edges.size() != 2 || !FlowSolver.isPumpRunning(level, pump)) return null;

        // Both pump ports must lead to distinct hose pulleys on a single path.
        BlockPos intake = null;
        BlockPos discharge = null;
        for (Edge edge : edges) {
            BlockPos opening = PipeGeometry.adjacentCell(graph, edge, pump.index());
            if (opening.equals(pump.pullCell())) {
                intake = traceToHose(graph, pump.index(), edge, false);
            } else if (opening.equals(pump.pushCell())) {
                discharge = traceToHose(graph, pump.index(), edge, true);
            }
        }
        if (intake == null || discharge == null || intake.equals(discharge)) return null;
        return new HosePulleyDirection(level, intake, discharge);
    }

    private static BlockPos traceToHose(Graph graph, int from, Edge edge, boolean pushing) {
        for (int hops = 0; hops < graph.nodes().size(); hops++) {
            int index = edge.other(from);
            Node node = graph.node(index);
            var edges = graph.edgesOf(index);
            if (node.isHandler() && edges.size() == 1) return node.pos();
            if (!node.isJunction() || edges.size() != 2) return null;

            Edge next = edges.getFirst() == edge ? edges.getLast() : edges.getFirst();
            if (node.isOneWayGate()) {
                var direction = pushing ? node.gateFlow() : node.gateFlow().getOpposite();
                if (!node.pos().relative(direction).equals(PipeGeometry.adjacentCell(graph, next, index))
                        || !node.pos().relative(direction.getOpposite())
                                .equals(PipeGeometry.adjacentCell(graph, edge, index))) {
                    return null;
                }
            }
            from = index;
            edge = next;
        }
        return null;
    }
}
