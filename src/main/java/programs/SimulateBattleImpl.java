package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.Program;
import com.battle.heroes.army.programs.SimulateBattle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Runs the round-based battle.
 *
 * <p>The game injects the logger into the {@code printBattleLog} field by its
 * name, so the field's name and type must stay unchanged.
 */
public class SimulateBattleImpl implements SimulateBattle {
    private PrintBattleLog printBattleLog; // Позволяет логировать. Использовать после каждой атаки юнита

    private static final Comparator<Unit> BY_ATTACK_DESCENDING =
            Comparator.comparingInt(Unit::getBaseAttack).reversed();

    @Override
    public void simulate(Army playerArmy, Army computerArmy) throws InterruptedException {
        if (playerArmy == null || computerArmy == null) {
            return;
        }

        List<Unit> playerOrder = copyUnits(playerArmy);
        List<Unit> computerOrder = copyUnits(computerArmy);

        int playerAlive = countAlive(playerOrder);
        int computerAlive = countAlive(computerOrder);
        if (playerAlive == 0 || computerAlive == 0) {
            return;
        }

        // Attack does not change during the battle. A one-time stable sort is
        // therefore equivalent to sorting the survivors at the start of every
        // round, and avoids re-sorting the whole army each round.
        playerOrder.sort(BY_ATTACK_DESCENDING);
        computerOrder.sort(BY_ATTACK_DESCENDING);

        while (true) {
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedException("Battle interrupted");
            }
            playerAlive = countAlive(playerOrder);
            computerAlive = countAlive(computerOrder);
            if (playerAlive == 0 || computerAlive == 0) {
                return;
            }

            int playerIndex = 0;
            int computerIndex = 0;

            while (true) {
                playerIndex = nextAlive(playerOrder, playerIndex);
                computerIndex = nextAlive(computerOrder, computerIndex);
                if (playerIndex >= playerOrder.size() && computerIndex >= computerOrder.size()) {
                    break;
                }

                // Player goes first, then the computer. If one side has already
                // used all its turns in this round, the other side continues.
                if (playerIndex < playerOrder.size()) {
                    Unit attacker = playerOrder.get(playerIndex++);
                    Unit target = attackAndLog(attacker);
                    if (deathHappened(attacker, target)) {
                        playerAlive = countAlive(playerOrder);
                        computerAlive = countAlive(computerOrder);
                        if (playerAlive == 0 || computerAlive == 0) {
                            return;
                        }
                    }
                }

                computerIndex = nextAlive(computerOrder, computerIndex);
                if (computerIndex < computerOrder.size()) {
                    Unit attacker = computerOrder.get(computerIndex++);
                    Unit target = attackAndLog(attacker);
                    if (deathHappened(attacker, target)) {
                        playerAlive = countAlive(playerOrder);
                        computerAlive = countAlive(computerOrder);
                        if (playerAlive == 0 || computerAlive == 0) {
                            return;
                        }
                    }
                }
            }
        }
    }

    private Unit attackAndLog(Unit attacker) throws InterruptedException {
        Program program = attacker.getProgram();
        Unit target = program == null ? null : program.attack();
        if (printBattleLog != null) {
            printBattleLog.printBattleLog(attacker, target);
        }
        return target;
    }

    private static boolean deathHappened(Unit attacker, Unit target) {
        return !attacker.isAlive() || (target != null && !target.isAlive());
    }

    private static int nextAlive(List<Unit> units, int fromIndex) {
        int index = fromIndex;
        while (index < units.size() && !units.get(index).isAlive()) {
            index++;
        }
        return index;
    }

    private static List<Unit> copyUnits(Army army) {
        List<Unit> copy = new ArrayList<>();
        if (army.getUnits() != null) {
            for (Unit unit : army.getUnits()) {
                if (unit != null) {
                    copy.add(unit);
                }
            }
        }
        return copy;
    }

    private static int countAlive(List<Unit> units) {
        int alive = 0;
        for (Unit unit : units) {
            if (unit.isAlive()) {
                alive++;
            }
        }
        return alive;
    }
}
