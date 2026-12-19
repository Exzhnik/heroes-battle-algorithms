package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static programs.TestUnits.gameTypes;
import static programs.TestUnits.shuffledGameTypes;
import static programs.TestUnits.unit;

class GeneratePresetImplTest {

    private final GeneratePresetImpl generator = new GeneratePresetImpl();

    @Test
    void gameBudgetSpendsAllPointsOnTheBestAvailableArmy() {
        Army army = generator.generate(gameTypes(), 1500);

        assertEquals(Map.of("Knight", 11L, "Swordsman", 11L, "Pikeman", 11L, "Archer", 9L),
                countByType(army));
        assertEquals(42, army.getUnits().size());
        assertEquals(1500, army.getPoints());
        assertEquals(1500, totalCost(army));
        assertEquals(150, totalAttack(army));
        assertEquals(805, totalHealth(army));
        assertValidArmy(army);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 19, 1500, 1540})
    void respectsBudgetLimitsAndBoardConstraints(int budget) {
        Army army = generator.generate(shuffledGameTypes(), budget);

        assertTrue(army.getPoints() <= budget, "budget " + budget);
        assertEquals(totalCost(army), army.getPoints(), "budget " + budget);
        assertTrue(countByType(army).values().stream().allMatch(count -> count <= 11), "budget " + budget);
        assertValidArmy(army);
    }

    @Test
    void prefersHigherAttackPerPoint() {
        Unit strong = unit("Strong", "Strong", 1, 10, 10, 0, 0);
        Unit weak = unit("Weak", "Weak", 100, 1, 10, 0, 0);

        Army army = generator.generate(List.of(weak, strong), 50);

        assertEquals(Map.of("Strong", 5L), countByType(army));
        assertEquals(50, army.getPoints());
    }

    @Test
    void breaksAttackTieByHealthPerPoint() {
        Unit fragile = unit("Fragile", "Fragile", 10, 5, 50, 0, 0);
        Unit sturdy = unit("Sturdy", "Sturdy", 40, 5, 50, 0, 0);

        Army army = generator.generate(List.of(fragile, sturdy), 150);

        assertEquals(Map.of("Sturdy", 3L), countByType(army));
        assertEquals(150, army.getPoints());
    }

    @Test
    void takesAtMostElevenPerTypeAndMovesToTheNextType() {
        Unit cheap = unit("Cheap", "Cheap", 1, 5, 1, 0, 0);
        Unit pricey = unit("Pricey", "Pricey", 1, 5, 100, 0, 0);

        Army army = generator.generate(List.of(pricey, cheap), 1000);

        assertEquals(Map.of("Cheap", 11L, "Pricey", 9L), countByType(army));
        assertEquals(911, army.getPoints());
        assertValidArmy(army);
    }

    @Test
    void createsFreshAliveUnitsAndLeavesInputUntouched() {
        List<Unit> templates = shuffledGameTypes();
        List<Unit> before = List.copyOf(templates);

        Army army = generator.generate(templates, 1500);

        assertEquals(before, templates);
        for (Unit template : templates) {
            assertEquals(0, template.getxCoordinate());
            assertEquals(0, template.getyCoordinate());
            for (Unit generated : army.getUnits()) {
                assertNotSame(template, generated);
                assertTrue(generated.isAlive());
                assertNull(generated.getProgram());
            }
        }

        Unit generatedKnight = army.getUnits().stream()
                .filter(unit -> unit.getUnitType().equals("Knight"))
                .findFirst()
                .orElseThrow();
        generatedKnight.getAttackBonuses().put("changed", 1.0);
        assertTrue(templates.stream()
                .flatMap(unit -> unit.getAttackBonuses().keySet().stream())
                .noneMatch("changed"::equals));
    }

    @Test
    void namesFollowTheTypeSpaceNumberFormatAndAreUnique() {
        Army army = generator.generate(shuffledGameTypes(), 1500);
        Map<String, Long> counts = countByType(army);

        Set<String> expectedNames = new HashSet<>();
        counts.forEach((type, count) -> {
            for (int number = 1; number <= count; number++) {
                expectedNames.add(type + " " + number);
            }
        });

        Set<String> actualNames = army.getUnits().stream().map(Unit::getName).collect(Collectors.toSet());
        assertEquals(expectedNames, actualNames);
        assertEquals(army.getUnits().size(), actualNames.size());
        assertTrue(army.getUnits().stream().allMatch(unit -> unit.getName().contains(" ")));
    }

    private static void assertValidArmy(Army army) {
        Set<String> cells = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (Unit unit : army.getUnits()) {
            assertTrue(unit.isAlive());
            assertNull(unit.getProgram());
            assertTrue(unit.getxCoordinate() >= 0 && unit.getxCoordinate() <= 2,
                    unit.getName() + " x=" + unit.getxCoordinate());
            assertTrue(unit.getyCoordinate() >= 0 && unit.getyCoordinate() <= 20,
                    unit.getName() + " y=" + unit.getyCoordinate());
            assertTrue(cells.add(unit.getxCoordinate() + ":" + unit.getyCoordinate()),
                    "two units share a cell");
            assertTrue(names.add(unit.getName()), "duplicate name " + unit.getName());
            assertTrue(unit.getName().matches("\\S+ \\d+"), "bad name " + unit.getName());
        }
    }

    private static Map<String, Long> countByType(Army army) {
        return army.getUnits().stream()
                .collect(Collectors.groupingBy(Unit::getUnitType, Collectors.counting()));
    }

    private static int totalCost(Army army) {
        return army.getUnits().stream().mapToInt(Unit::getCost).sum();
    }

    private static int totalAttack(Army army) {
        return army.getUnits().stream().mapToInt(Unit::getBaseAttack).sum();
    }

    private static int totalHealth(Army army) {
        return army.getUnits().stream().mapToInt(Unit::getHealth).sum();
    }
}
