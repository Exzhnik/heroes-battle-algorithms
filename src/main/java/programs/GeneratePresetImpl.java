package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.GeneratePreset;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the computer army greedily by attack/cost and then health/cost.
 *
 * <p>The supplied list is treated as a list of templates. Every selected unit is
 * a fresh object, so changing the generated army never changes the templates.
 */
public class GeneratePresetImpl implements GeneratePreset {

    private static final int MAX_UNITS_PER_TYPE = 11;
    private static final int BOARD_HEIGHT = 21;

    /**
     * The computer starts on the left, in columns x = 0..2. The first pass fills
     * the non-corridor rows from the front column to the back column. Rows with
     * y % 3 == 1 stay empty, giving rear units a route through the formation.
     * The remaining corridor cells are used only if an unusual input offers more
     * than the 44 units possible for the four game types.
     */
    private static final List<Cell> FORMATION = buildFormation();

    /** Higher attack per point first, then higher health per point. */
    private static final Comparator<Unit> BY_EFFICIENCY = (first, second) -> {
        int byAttack = compareRatiosDescending(
                first.getBaseAttack(), first.getCost(),
                second.getBaseAttack(), second.getCost());
        if (byAttack != 0) {
            return byAttack;
        }
        int byHealth = compareRatiosDescending(
                first.getHealth(), first.getCost(),
                second.getHealth(), second.getCost());
        if (byHealth != 0) {
            return byHealth;
        }
        // For equal efficiency prefer the larger purchase: this reduces the
        // unspent remainder (for the game's 1500 points it uses the budget in full).
        return Integer.compare(second.getCost(), first.getCost());
    };

    /** Selected groups are placed with sturdier types in the front column. */
    private static final Comparator<Selection> BY_HEALTH_DESCENDING =
            Comparator.comparingInt((Selection selection) -> selection.type().getHealth()).reversed()
                    .thenComparing(selection -> selection.type().getBaseAttack(),
                            Comparator.reverseOrder())
                    .thenComparing(selection -> selection.type().getUnitType());

    @Override
    public Army generate(List<Unit> unitList, int maxPoints) {
        List<Unit> units = new ArrayList<>();

        if (unitList == null || unitList.isEmpty() || maxPoints <= 0) {
            return new Army(units);
        }

        List<Unit> types = new ArrayList<>();
        for (Unit template : unitList) {
            if (isUsableTemplate(template)) {
                types.add(template);
            }
        }
        types.sort(BY_EFFICIENCY);

        Map<String, Integer> takenByType = new HashMap<>();
        List<Selection> selections = new ArrayList<>();
        long budget = maxPoints;
        int totalSelected = 0;

        for (Unit template : types) {
            if (totalSelected >= FORMATION.size()) {
                break;
            }

            String type = template.getUnitType();
            int alreadyTaken = takenByType.getOrDefault(type, 0);
            int capacity = Math.min(MAX_UNITS_PER_TYPE - alreadyTaken,
                    FORMATION.size() - totalSelected);
            if (capacity <= 0) {
                continue;
            }

            int affordable = (int) Math.min(capacity, budget / template.getCost());
            int count = Math.min(capacity, affordable);
            if (count <= 0) {
                continue;
            }

            selections.add(new Selection(template, count));
            takenByType.put(type, alreadyTaken + count);
            totalSelected += count;
            budget -= (long) count * template.getCost();
        }

        // Sorting only the selected groups keeps placement independent of the
        // number of copies: O(t log t) instead of sorting all k units.
        selections.sort(BY_HEALTH_DESCENDING);

        Map<String, Integer> nextNameNumber = new HashMap<>();
        int formationIndex = 0;
        for (Selection selection : selections) {
            Unit template = selection.type();
            String type = template.getUnitType();
            for (int i = 0; i < selection.count(); i++) {
                int number = nextNameNumber.merge(type, 1, Integer::sum);
                Unit unit = copyUnit(template, type + " " + number);
                Cell cell = FORMATION.get(formationIndex++);
                unit.setxCoordinate(cell.x());
                unit.setyCoordinate(cell.y());
                units.add(unit);
            }
        }

        Army army = new Army(units);
        army.setPoints((int) (maxPoints - budget));
        return army;
    }

    private static boolean isUsableTemplate(Unit template) {
        return template != null
                && template.getUnitType() != null
                && !template.getUnitType().isBlank()
                && template.getCost() > 0;
    }

    /**
     * Compares a/b and c/d without floating-point arithmetic. Denominators are
     * positive by the time this comparator is called.
     */
    private static int compareRatiosDescending(int a, int b, int c, int d) {
        return Long.compare((long) c * b, (long) a * d);
    }

    private static Unit copyUnit(Unit template, String name) {
        return new Unit(
                name,
                template.getUnitType(),
                template.getHealth(),
                template.getBaseAttack(),
                template.getCost(),
                template.getAttackType(),
                copyBonuses(template.getAttackBonuses()),
                copyBonuses(template.getDefenceBonuses()),
                0,
                0
        );
    }

    private static Map<String, Double> copyBonuses(Map<String, Double> bonuses) {
        return bonuses == null ? new HashMap<>() : new HashMap<>(bonuses);
    }

    private static List<Cell> buildFormation() {
        List<Cell> cells = new ArrayList<>(3 * BOARD_HEIGHT);

        // 42 main cells: front column first, three columns in total.
        for (int x = 2; x >= 0; x--) {
            for (int y = 0; y < BOARD_HEIGHT; y++) {
                if (y % 3 != 1) {
                    cells.add(new Cell(x, y));
                }
            }
        }

        // Remaining corridor cells, used only beyond the normal 44-unit maximum.
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < BOARD_HEIGHT; y++) {
                if (y % 3 == 1) {
                    cells.add(new Cell(x, y));
                }
            }
        }
        return List.copyOf(cells);
    }

    private record Cell(int x, int y) {
    }

    private record Selection(Unit type, int count) {
    }
}
