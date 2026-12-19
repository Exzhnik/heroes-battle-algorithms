package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static programs.TestUnits.at;
import static programs.TestUnits.deadAt;
import static programs.TestUnits.unit;

class UnitTargetPathFinderImplTest {

    private static final int WIDTH = 27;
    private static final int HEIGHT = 21;
    private static final int[][] STEPS = {
            {-1, -1}, {-1, 0}, {-1, 1}, {0, -1},
            {0, 1}, {1, -1}, {1, 0}, {1, 1}
    };

    private final UnitTargetPathFinderImpl finder = new UnitTargetPathFinderImpl();

    @Test
    void findsAShortestDiagonalPathAndIncludesBothEndpoints() {
        Unit start = at("start", 1, 1);
        Unit goal = at("goal", 4, 4);

        List<Edge> path = finder.getTargetPath(start, goal, List.of(start, goal));

        assertEquals(4, path.size()); // Chebyshev distance 3 means three moves.
        assertTrue(isValidShortestPath(path, start, goal, List.of(start, goal), 3));
    }

    @Test
    void returnsOnePointWhenStartAndGoalCoincide() {
        Unit first = at("first", 5, 5);
        Unit second = at("second", 5, 5);

        List<Edge> path = finder.getTargetPath(first, second, List.of(first, second));

        assertEquals(1, path.size());
        assertEquals(5, path.get(0).getX());
        assertEquals(5, path.get(0).getY());
    }

    @Test
    void returnsEmptyWhenAWallBlocksTheWay() {
        Unit start = at("start", 0, 10);
        Unit goal = at("goal", 20, 10);
        List<Unit> existing = new ArrayList<>(List.of(start, goal));
        for (int y = 0; y < HEIGHT; y++) {
            existing.add(unit("wall-" + y, "Test", 1, 1, 10, 10, y));
        }

        assertTrue(finder.getTargetPath(start, goal, existing).isEmpty());
    }

    @Test
    void deadUnitsDoNotBlockCells() {
        Unit start = at("start", 0, 10);
        Unit goal = at("goal", 2, 10);
        List<Unit> existing = new ArrayList<>(List.of(start, goal));
        for (int y = 0; y < HEIGHT; y++) {
            existing.add(deadAt("corpse-" + y, 1, y));
        }

        List<Edge> path = finder.getTargetPath(start, goal, existing);

        assertEquals(3, path.size());
        assertTrue(isValidShortestPath(path, start, goal, existing, 2));
    }

    @Test
    void goesAroundAnAliveWallInsteadOfThroughIt() {
        Unit start = at("start", 5, 10);
        Unit goal = at("goal", 15, 10);
        List<Unit> existing = new ArrayList<>(List.of(start, goal));
        for (int y = 1; y < HEIGHT; y++) {
            existing.add(unit("wall-" + y, "Test", 1, 1, 10, 10, y));
        }

        List<Edge> path = finder.getTargetPath(start, goal, existing);

        // Either end of the wall is reached in ten king moves from each side.
        assertEquals(21, path.size());
        assertTrue(isValidShortestPath(path, start, goal, existing, 20));
    }

    @Test
    void doesNotMutateUnitCoordinatesOrExistingList() {
        Unit start = at("start", 3, 3);
        Unit goal = at("goal", 9, 9);
        Unit blocker = at("blocker", 5, 5);
        List<Unit> existing = new ArrayList<>(List.of(start, goal, blocker));
        List<Unit> snapshot = List.copyOf(existing);

        finder.getTargetPath(start, goal, existing);

        assertEquals(snapshot, existing);
        assertEquals(3, start.getxCoordinate());
        assertEquals(3, start.getyCoordinate());
        assertEquals(9, goal.getxCoordinate());
        assertEquals(9, goal.getyCoordinate());
    }

    @Test
    void nullAndOutOfBoundsEndpointsAreRejected() {
        Unit start = at("start", 0, 0);
        Unit goal = at("goal", 0, 1);
        assertTrue(finder.getTargetPath(null, goal, List.of()).isEmpty());
        assertTrue(finder.getTargetPath(start, null, List.of()).isEmpty());

        Unit outside = unit("outside", "Test", 1, 1, 1, 27, 0);
        assertTrue(finder.getTargetPath(outside, goal, List.of(outside, goal)).isEmpty());
        assertTrue(finder.getTargetPath(start, outside, List.of(start, outside)).isEmpty());
    }

    @Test
    void randomizedBoardsHaveTheSameOptimumAsAnIndependentBfs() {
        Random random = new Random(20261219L);

        for (int round = 0; round < 250; round++) {
            int startX;
            int startY;
            int goalX;
            int goalY;
            do {
                startX = random.nextInt(WIDTH);
                startY = random.nextInt(HEIGHT);
                goalX = random.nextInt(WIDTH);
                goalY = random.nextInt(HEIGHT);
            } while (startX == goalX && startY == goalY);

            Unit start = at("start", startX, startY);
            Unit goal = at("goal", goalX, goalY);
            List<Unit> existing = new ArrayList<>(List.of(start, goal));

            for (int x = 0; x < WIDTH; x++) {
                for (int y = 0; y < HEIGHT; y++) {
                    if ((x == startX && y == startY) || (x == goalX && y == goalY)) {
                        continue;
                    }
                    int roll = random.nextInt(100);
                    if (roll < 30) {
                        existing.add(unit("blocker-" + x + "-" + y, "Test", 10, 1, 10, x, y));
                    } else if (roll < 38) {
                        existing.add(deadAt("corpse-" + x + "-" + y, x, y));
                    }
                }
            }

            int optimum = bfsDistance(startX, startY, goalX, goalY, existing, start, goal);
            List<Edge> path = finder.getTargetPath(start, goal, existing);

            if (optimum < 0) {
                assertTrue(path.isEmpty(), "round " + round + " should be unreachable");
            } else {
                assertEquals(optimum + 1, path.size(), "round " + round + " path length");
                assertTrue(isValidShortestPath(path, start, goal, existing, optimum),
                        "round " + round + " invalid path");
            }
        }
    }

    @Test
    void openBoardTakesTheDirectRoute() {
        Unit start = at("start", 0, 10);
        Unit goal = at("goal", 26, 10);

        List<Edge> path = finder.getTargetPath(start, goal, List.of(start, goal));

        assertEquals(27, path.size());
        assertTrue(isValidShortestPath(path, start, goal, List.of(start, goal), 26));
    }

    private static int bfsDistance(int startX, int startY, int goalX, int goalY,
                                   List<Unit> existing, Unit start, Unit goal) {
        boolean[][] blocked = new boolean[WIDTH][HEIGHT];
        for (Unit unit : existing) {
            if (unit == null || !unit.isAlive() || unit == start || unit == goal) {
                continue;
            }
            int x = unit.getxCoordinate();
            int y = unit.getyCoordinate();
            if (x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT) {
                blocked[x][y] = true;
            }
        }

        int[][] distance = new int[WIDTH][HEIGHT];
        for (int[] row : distance) {
            Arrays.fill(row, -1);
        }
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        distance[startX][startY] = 0;
        queue.add(new int[]{startX, startY});

        while (!queue.isEmpty()) {
            int[] current = queue.poll();
            if (current[0] == goalX && current[1] == goalY) {
                return distance[goalX][goalY];
            }
            for (int[] step : STEPS) {
                int nx = current[0] + step[0];
                int ny = current[1] + step[1];
                if (nx < 0 || nx >= WIDTH || ny < 0 || ny >= HEIGHT
                        || distance[nx][ny] != -1 || blocked[nx][ny]) {
                    continue;
                }
                distance[nx][ny] = distance[current[0]][current[1]] + 1;
                queue.add(new int[]{nx, ny});
            }
        }
        return -1;
    }

    private static boolean isValidShortestPath(List<Edge> path, Unit start, Unit goal,
                                               List<Unit> existing, int expectedDistance) {
        if (path.isEmpty() || path.size() != expectedDistance + 1) {
            return false;
        }
        Edge first = path.get(0);
        Edge last = path.get(path.size() - 1);
        if (first.getX() != start.getxCoordinate() || first.getY() != start.getyCoordinate()
                || last.getX() != goal.getxCoordinate() || last.getY() != goal.getyCoordinate()) {
            return false;
        }

        Set<String> occupied = new HashSet<>();
        for (Unit unit : existing) {
            if (unit != null && unit.isAlive() && unit != start && unit != goal) {
                occupied.add(unit.getxCoordinate() + ":" + unit.getyCoordinate());
            }
        }

        Set<String> visited = new HashSet<>();
        for (int i = 0; i < path.size(); i++) {
            Edge edge = path.get(i);
            if (edge.getX() < 0 || edge.getX() >= WIDTH || edge.getY() < 0 || edge.getY() >= HEIGHT) {
                return false;
            }
            if (!visited.add(edge.getX() + ":" + edge.getY())) {
                return false;
            }
            if (i > 0) {
                Edge previous = path.get(i - 1);
                int dx = Math.abs(edge.getX() - previous.getX());
                int dy = Math.abs(edge.getY() - previous.getY());
                if (dx > 1 || dy > 1 || (dx == 0 && dy == 0)) {
                    return false;
                }
            }
            if (i > 0 && i < path.size() - 1 && occupied.contains(edge.getX() + ":" + edge.getY())) {
                return false;
            }
        }
        return true;
    }
}
