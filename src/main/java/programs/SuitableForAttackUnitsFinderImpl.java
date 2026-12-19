package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.SuitableForAttackUnitsFinder;

import java.util.ArrayList;
import java.util.List;

/**
 * Returns the closest living target to the attacking side in every horizontal
 * row y. The input rows are the three X layers of the target army.
 *
 * <p>For a left-army target the attacker is on the right, so the rightmost
 * living unit in a y row is suitable. For a right-army target the attacker is
 * on the left, so the leftmost living unit is suitable.
 */
public class SuitableForAttackUnitsFinderImpl implements SuitableForAttackUnitsFinder {

    private static final int BOARD_HEIGHT = 21;

    @Override
    public List<Unit> getSuitableUnits(List<List<Unit>> unitsByRow, boolean isLeftArmyTarget) {
        List<Unit> suitable = new ArrayList<>();
        if (unitsByRow == null || unitsByRow.isEmpty()) {
            return suitable;
        }

        Unit[] closestByRow = new Unit[BOARD_HEIGHT];

        for (List<Unit> xLayer : unitsByRow) {
            if (xLayer == null) {
                continue;
            }
            for (Unit unit : xLayer) {
                if (unit == null || !unit.isAlive()) {
                    continue;
                }
                int y = unit.getyCoordinate();
                if (y < 0 || y >= BOARD_HEIGHT) {
                    continue;
                }

                Unit current = closestByRow[y];
                if (current == null || isCloserToAttacker(unit, current, isLeftArmyTarget)) {
                    closestByRow[y] = unit;
                }
            }
        }

        for (Unit unit : closestByRow) {
            if (unit != null) {
                suitable.add(unit);
            }
        }
        return suitable;
    }

    private static boolean isCloserToAttacker(Unit candidate, Unit current, boolean isLeftArmyTarget) {
        // Left target -> attacker on the right -> greater x is closer.
        // Right target -> attacker on the left -> smaller x is closer.
        return isLeftArmyTarget
                ? candidate.getxCoordinate() > current.getxCoordinate()
                : candidate.getxCoordinate() < current.getxCoordinate();
    }
}
