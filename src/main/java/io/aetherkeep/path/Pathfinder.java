package io.aetherkeep.path;

import io.aetherkeep.map.GameMap;
import io.aetherkeep.map.GridPos;

import java.util.*;

/**
 * Deterministic A* pathfinder with dynamic tower obstacle support.
 */
public final class Pathfinder {
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private Pathfinder() {}

    public static List<GridPos> findPath(GameMap map, GridPos start, GridPos goal, Set<GridPos> blocked) {
        if (start == null || goal == null) return List.of();
        if (start.equals(goal)) return List.of(start);

        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingInt(n -> n.f));
        Map<GridPos, Integer> gScore = new HashMap<>();
        Map<GridPos, GridPos> cameFrom = new HashMap<>();
        Set<GridPos> closed = new HashSet<>();

        gScore.put(start, 0);
        open.add(new Node(start, start.manhattan(goal)));

        while (!open.isEmpty()) {
            Node current = open.poll();
            GridPos pos = current.pos;
            if (pos.equals(goal)) {
                return reconstruct(cameFrom, pos);
            }
            if (!closed.add(pos)) continue;

            int baseG = gScore.getOrDefault(pos, Integer.MAX_VALUE / 2);
            for (int[] d : DIRS) {
                int nx = pos.x() + d[0];
                int ny = pos.y() + d[1];
                if (!map.isWalkableBase(nx, ny)) continue;
                GridPos next = new GridPos(nx, ny);
                if (closed.contains(next)) continue;
                if (!next.equals(goal) && blocked.contains(next)) continue;

                int tentativeG = baseG + 1;
                if (tentativeG < gScore.getOrDefault(next, Integer.MAX_VALUE)) {
                    cameFrom.put(next, pos);
                    gScore.put(next, tentativeG);
                    open.add(new Node(next, tentativeG + next.manhattan(goal)));
                }
            }
        }
        return List.of();
    }

    public static boolean allSpawnsHavePath(GameMap map, Set<GridPos> blocked) {
        GridPos nexus = map.nexus();
        if (nexus == null) return false;
        for (GridPos spawn : map.spawns()) {
            if (findPath(map, spawn, nexus, blocked).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static List<GridPos> reconstruct(Map<GridPos, GridPos> cameFrom, GridPos goal) {
        LinkedList<GridPos> path = new LinkedList<>();
        GridPos cur = goal;
        path.addFirst(cur);
        while (cameFrom.containsKey(cur)) {
            cur = cameFrom.get(cur);
            path.addFirst(cur);
        }
        return path;
    }

    private record Node(GridPos pos, int f) {}
}
