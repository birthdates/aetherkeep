package io.aetherkeep.net;

import io.aetherkeep.entity.Tower;
import io.aetherkeep.entity.TowerType;
import io.aetherkeep.map.GameMap;
import io.aetherkeep.map.GridPos;

import java.util.*;

/**
 * BFS-based Aether power conduit graph.
 * Nexus and Aether Crystals act as root power sources. Relays extend the grid,
 * and towers within range of any powered node operate at full efficiency.
 */
public final class AetherGrid {
    public static final double SOURCE_LINK_RANGE = 5.4;
    public static final double RELAY_LINK_RANGE = 5.2;

    public record ConduitLink(double x1, double y1, double x2, double y2, boolean active) {}

    private AetherGrid() {}

    public static List<ConduitLink> recomputePower(GameMap map, Collection<Tower> towers) {
        for (Tower t : towers) {
            t.powered = false;
        }

        List<GridPos> sources = new ArrayList<>();
        if (map.nexus() != null) sources.add(map.nexus());
        sources.addAll(map.crystals());

        Queue<GridPos> queue = new ArrayDeque<>(sources);
        Set<GridPos> visitedNodes = new HashSet<>(sources);
        List<ConduitLink> links = new ArrayList<>();

        List<Tower> relays = new ArrayList<>();
        for (Tower t : towers) {
            if (t.type == TowerType.RELAY) relays.add(t);
        }

        // BFS through relays from power sources
        while (!queue.isEmpty()) {
            GridPos node = queue.poll();
            double maxRange = sources.contains(node) ? SOURCE_LINK_RANGE : RELAY_LINK_RANGE;
            for (Tower relay : relays) {
                if (node.distanceTo(relay.pos) <= maxRange) {
                    if (!relay.powered) {
                        relay.powered = true;
                        links.add(new ConduitLink(
                                node.x() + 0.5, node.y() + 0.5,
                                relay.pos.x() + 0.5, relay.pos.y() + 0.5,
                                true));
                    }
                    if (visitedNodes.add(relay.pos)) {
                        queue.add(relay.pos);
                    }
                }
            }
        }

        // Power non-relay towers from any active source or powered relay
        for (Tower t : towers) {
            if (t.type == TowerType.RELAY) continue;
            GridPos bestNode = null;
            double bestDist = Double.MAX_VALUE;
            for (GridPos node : visitedNodes) {
                double d = node.distanceTo(t.pos);
                double limit = sources.contains(node) ? SOURCE_LINK_RANGE : RELAY_LINK_RANGE;
                if (d <= limit && d < bestDist) {
                    bestDist = d;
                    bestNode = node;
                }
            }
            if (bestNode != null) {
                t.powered = true;
                links.add(new ConduitLink(
                        bestNode.x() + 0.5, bestNode.y() + 0.5,
                        t.pos.x() + 0.5, t.pos.y() + 0.5,
                        true));
            }
        }

        return links;
    }
}
