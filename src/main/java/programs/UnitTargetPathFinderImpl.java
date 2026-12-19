package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import com.battle.heroes.army.programs.UnitTargetPathFinder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Shortest path on the 27 x 21 board using A* with diagonal moves.
 *
 * <p>Every step costs one, so the admissible and consistent heuristic is
 * Chebyshev distance: max(|dx|, |dy|). All living units except the attacker and
 * the target are obstacles.
 */
public class UnitTargetPathFinderImpl implements UnitTargetPathFinder {

    private static final int WIDTH = 27;
    private static final int HEIGHT = 21;
    private static final int CELL_COUNT = WIDTH * HEIGHT;
    private static final int INFINITY = Integer.MAX_VALUE;

    private static final int[] DX = {-1, -1, -1, 0, 0, 1, 1, 1};
    private static final int[] DY = {-1, 0, 1, -1, 1, -1, 0, 1};

    @Override
    public List<Edge> getTargetPath(Unit attackUnit, Unit targetUnit, List<Unit> existingUnitList) {
        if (attackUnit == null || targetUnit == null) {
            return new ArrayList<>();
        }

        int startX = attackUnit.getxCoordinate();
        int startY = attackUnit.getyCoordinate();
        int goalX = targetUnit.getxCoordinate();
        int goalY = targetUnit.getyCoordinate();
        if (!inside(startX, startY) || !inside(goalX, goalY)) {
            return new ArrayList<>();
        }

        int startId = id(startX, startY);
        int goalId = id(goalX, goalY);
        if (startId == goalId) {
            List<Edge> singlePoint = new ArrayList<>();
            singlePoint.add(new Edge(startX, startY));
            return singlePoint;
        }

        boolean[] blocked = new boolean[CELL_COUNT];
        if (existingUnitList != null) {
            for (Unit unit : existingUnitList) {
                if (unit == null || !unit.isAlive() || unit == attackUnit || unit == targetUnit) {
                    continue;
                }
                int x = unit.getxCoordinate();
                int y = unit.getyCoordinate();
                if (inside(x, y)) {
                    blocked[id(x, y)] = true;
                }
            }
        }
        // The two endpoints are always allowed even if the caller included them
        // in the obstacle list (the game does).
        blocked[startId] = false;
        blocked[goalId] = false;

        int[] bestG = new int[CELL_COUNT];
        int[] parent = new int[CELL_COUNT];
        boolean[] closed = new boolean[CELL_COUNT];
        Arrays.fill(bestG, INFINITY);
        Arrays.fill(parent, -1);

        PriorityQueue<Node> open = new PriorityQueue<>((first, second) -> {
            int byEstimate = Integer.compare(first.f, second.f);
            if (byEstimate != 0) {
                return byEstimate;
            }
            // On an f-score tie prefer the node closer to the goal. This does
            // not change the result; it avoids exploring equally long detours.
            int byDepth = Integer.compare(second.g, first.g);
            if (byDepth != 0) {
                return byDepth;
            }
            return Integer.compare(first.id, second.id);
        });

        bestG[startId] = 0;
        open.add(new Node(startId, 0, heuristic(startX, startY, goalX, goalY)));

        while (!open.isEmpty()) {
            Node current = open.poll();
            if (closed[current.id] || current.g != bestG[current.id]) {
                continue;
            }
            closed[current.id] = true;

            if (current.id == goalId) {
                return reconstruct(parent, goalId, startId);
            }

            int x = current.id / HEIGHT;
            int y = current.id % HEIGHT;
            for (int direction = 0; direction < DX.length; direction++) {
                int nextX = x + DX[direction];
                int nextY = y + DY[direction];
                if (!inside(nextX, nextY)) {
                    continue;
                }

                int nextId = id(nextX, nextY);
                if (closed[nextId] || blocked[nextId]) {
                    continue;
                }

                int candidateG = current.g + 1;
                if (candidateG < bestG[nextId]) {
                    bestG[nextId] = candidateG;
                    parent[nextId] = current.id;
                    int estimate = candidateG + heuristic(nextX, nextY, goalX, goalY);
                    open.add(new Node(nextId, candidateG, estimate));
                }
            }
        }

        return new ArrayList<>();
    }

    private static List<Edge> reconstruct(int[] parent, int goalId, int startId) {
        List<Edge> path = new ArrayList<>();
        int current = goalId;
        while (true) {
            path.add(new Edge(current / HEIGHT, current % HEIGHT));
            if (current == startId) {
                break;
            }
            current = parent[current];
            if (current == -1) {
                return new ArrayList<>();
            }
        }
        Collections.reverse(path);
        return path;
    }

    private static int heuristic(int x, int y, int goalX, int goalY) {
        return Math.max(Math.abs(goalX - x), Math.abs(goalY - y));
    }

    private static boolean inside(int x, int y) {
        return x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT;
    }

    private static int id(int x, int y) {
        return x * HEIGHT + y;
    }

    private record Node(int id, int g, int f) {
    }
}
