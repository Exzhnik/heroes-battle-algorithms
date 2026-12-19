package programs;

import com.battle.heroes.army.Unit;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static programs.TestUnits.at;
import static programs.TestUnits.deadAt;

class SuitableForAttackUnitsFinderImplTest {

    private final SuitableForAttackUnitsFinderImpl finder = new SuitableForAttackUnitsFinderImpl();

    @Test
    void denseLeftArmyTargetUsesTheRightmostLayer() {
        List<List<Unit>> rows = List.of(
                List.of(at("left-5", 0, 5), at("left-6", 0, 6), at("left-7", 0, 7)),
                List.of(at("middle-5", 1, 5), at("middle-6", 1, 6), at("middle-7", 1, 7)),
                List.of(at("right-5", 2, 5), at("right-6", 2, 6), at("right-7", 2, 7))
        );

        assertEquals(Set.of("right-5", "right-6", "right-7"), names(finder.getSuitableUnits(rows, true)));
    }

    @Test
    void denseRightArmyTargetUsesTheLeftmostLayer() {
        List<List<Unit>> rows = List.of(
                List.of(at("left-5", 24, 5), at("left-6", 24, 6), at("left-7", 24, 7)),
                List.of(at("middle-5", 25, 5), at("middle-6", 25, 6), at("middle-7", 25, 7)),
                List.of(at("right-5", 26, 5), at("right-6", 26, 6), at("right-7", 26, 7))
        );

        assertEquals(Set.of("left-5", "left-6", "left-7"), names(finder.getSuitableUnits(rows, false)));
    }

    @Test
    void anEmptyLayerDoesNotMakeARearUnitASecondTarget() {
        List<List<Unit>> rows = List.of(
                List.of(at("far-left", 0, 4), at("left-only", 0, 9)),
                List.of(),
                List.of(at("right-target", 2, 4))
        );

        // The rightmost living unit is the only target on row y=4.
        assertEquals(Set.of("right-target", "left-only"), names(finder.getSuitableUnits(rows, true)));
        // From the left, the leftmost living unit hides the one behind it.
        assertEquals(Set.of("far-left", "left-only"), names(finder.getSuitableUnits(rows, false)));
    }

    @Test
    void deadNearestUnitFallsBackToTheNextLivingUnit() {
        List<List<Unit>> rows = List.of(
                List.of(at("back", 0, 3)),
                List.of(at("middle", 1, 3)),
                List.of(deadAt("dead-front", 2, 3))
        );

        assertEquals(Set.of("middle"), names(finder.getSuitableUnits(rows, true)));
        assertEquals(Set.of("back"), names(finder.getSuitableUnits(rows, false)));
    }

    @Test
    void deadUnitsNeverBecomeTargets() {
        List<List<Unit>> rows = List.of(
                List.of(deadAt("a", 0, 1)),
                List.of(deadAt("b", 1, 1), deadAt("c", 1, 2)),
                List.of(deadAt("d", 2, 1))
        );

        assertTrue(finder.getSuitableUnits(rows, true).isEmpty());
        assertTrue(finder.getSuitableUnits(rows, false).isEmpty());
    }

    @Test
    void fullFormationReturnsExactlyOneTargetPerHorizontalRow() {
        List<List<Unit>> rows = new ArrayList<>();
        for (int x = 0; x < 3; x++) {
            List<Unit> layer = new ArrayList<>();
            for (int y = 0; y < 21; y++) {
                layer.add(at("u-" + x + "-" + y, x, y));
            }
            rows.add(layer);
        }

        List<Unit> leftTargets = finder.getSuitableUnits(rows, true);
        List<Unit> rightTargets = finder.getSuitableUnits(rows, false);

        assertEquals(21, leftTargets.size());
        assertEquals(21, rightTargets.size());
        assertTrue(leftTargets.stream().allMatch(unit -> unit.getxCoordinate() == 2));
        assertTrue(rightTargets.stream().allMatch(unit -> unit.getxCoordinate() == 0));
    }

    @Test
    void handlesEmptyAndMissingRows() {
        assertTrue(finder.getSuitableUnits(null, true).isEmpty());
        assertTrue(finder.getSuitableUnits(List.of(), false).isEmpty());
        assertTrue(finder.getSuitableUnits(List.of(List.of(), List.of(), List.of()), true).isEmpty());

        List<List<Unit>> withNullLayer = new ArrayList<>();
        withNullLayer.add(null);
        withNullLayer.add(List.of(at("only", 1, 4)));
        withNullLayer.add(null);
        assertEquals(Set.of("only"), names(finder.getSuitableUnits(withNullLayer, true)));
    }

    @Test
    void doesNotModifyTheInputAndReturnsAMutableList() {
        List<Unit> left = new ArrayList<>(List.of(at("A", 24, 1)));
        List<Unit> right = new ArrayList<>(List.of(at("B", 25, 1), at("C", 25, 2)));
        List<List<Unit>> rows = new ArrayList<>(List.of(left, List.of(), right));

        List<Unit> result = finder.getSuitableUnits(rows, false);

        assertEquals(3, rows.size());
        assertEquals(List.of("A"), left.stream().map(Unit::getName).toList());
        assertEquals(List.of("B", "C"), right.stream().map(Unit::getName).toList());
        assertDoesNotThrow(() -> Collections.shuffle(result));
    }

    @Test
    void randomizedRowsMatchTheClosestLivingUnitDefinition() {
        Random random = new Random(17L);

        for (int round = 0; round < 300; round++) {
            boolean leftTarget = random.nextBoolean();
            int firstX = leftTarget ? 0 : 24;
            List<List<Unit>> rows = new ArrayList<>();
            for (int x = 0; x < 3; x++) {
                List<Unit> layer = new ArrayList<>();
                for (int y = 0; y < 21; y++) {
                    int roll = random.nextInt(5);
                    if (roll == 1 || roll == 2) {
                        layer.add(at("u-" + x + "-" + y, firstX + x, y));
                    } else if (roll == 3) {
                        layer.add(deadAt("d-" + x + "-" + y, firstX + x, y));
                    }
                }
                rows.add(layer);
            }

            Set<String> expected = expectedNames(rows, leftTarget);
            Set<String> actual = names(finder.getSuitableUnits(rows, leftTarget));
            assertEquals(expected, actual, "round " + round + ", leftTarget=" + leftTarget);
        }
    }

    private static Set<String> expectedNames(List<List<Unit>> rows, boolean leftTarget) {
        Set<String> expected = new HashSet<>();
        for (int y = 0; y < 21; y++) {
            Unit best = null;
            for (List<Unit> layer : rows) {
                for (Unit unit : layer) {
                    if (!unit.isAlive() || unit.getyCoordinate() != y) {
                        continue;
                    }
                    if (best == null
                            || (leftTarget && unit.getxCoordinate() > best.getxCoordinate())
                            || (!leftTarget && unit.getxCoordinate() < best.getxCoordinate())) {
                        best = unit;
                    }
                }
            }
            if (best != null) {
                expected.add(best.getName());
            }
        }
        return expected;
    }

    private static Set<String> names(List<Unit> units) {
        return units.stream().map(Unit::getName).collect(Collectors.toSet());
    }
}
