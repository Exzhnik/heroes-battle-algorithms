package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.Program;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Shared builders for small, deterministic test armies.
 */
final class TestUnits {

    static final String CLOSE_COMBAT = "Close combat";
    static final String RANGED_COMBAT = "Ranged combat";

    private TestUnits() {
    }

    static Unit unit(String name, String type, int health, int attack, int cost, int x, int y) {
        return new Unit(
                name,
                type,
                health,
                attack,
                cost,
                "Archer".equals(type) ? RANGED_COMBAT : CLOSE_COMBAT,
                new HashMap<>(),
                new HashMap<>(),
                x,
                y
        );
    }

    static Unit unit(String name, int health, int attack, int cost, int x, int y) {
        return unit(name, name, health, attack, cost, x, y);
    }

    /** A combatant without coordinates matters only for simulation tests. */
    static Unit fighter(String name, int health, int attack) {
        return unit(name, "Test", health, attack, 10, 0, 0);
    }

    static Unit at(String name, int x, int y) {
        return unit(name, "Test", 10, 1, 10, x, y);
    }

    static Unit deadAt(String name, int x, int y) {
        Unit unit = at(name, x, y);
        unit.setAlive(false);
        return unit;
    }

    static Army army(Unit... units) {
        List<Unit> list = new ArrayList<>();
        for (Unit unit : units) {
            list.add(unit);
        }
        return new Army(list);
    }

    static Army army(List<Unit> units) {
        return new Army(new ArrayList<>(units));
    }

    static List<Unit> gameTypes() {
        List<Unit> types = new ArrayList<>();
        types.add(unit("Knight", "Knight", 30, 5, 50, 0, 0));
        types.add(unit("Swordsman", "Swordsman", 20, 4, 40, 0, 0));
        types.add(unit("Pikeman", "Pikeman", 15, 3, 30, 0, 0));
        types.add(unit("Archer", "Archer", 10, 2, 20, 0, 0));
        return types;
    }

    static List<Unit> shuffledGameTypes() {
        List<Unit> types = gameTypes();
        List<Unit> shuffled = new ArrayList<>();
        shuffled.add(types.get(3));
        shuffled.add(types.get(0));
        shuffled.add(types.get(2));
        shuffled.add(types.get(1));
        return shuffled;
    }

    static Unit firstAlive(Army army) {
        for (Unit unit : army.getUnits()) {
            if (unit.isAlive()) {
                return unit;
            }
        }
        return null;
    }

    static int aliveCount(Army army) {
        int alive = 0;
        for (Unit unit : army.getUnits()) {
            if (unit.isAlive()) {
                alive++;
            }
        }
        return alive;
    }

    /** The same damage rule as the supplied game programs. */
    static Unit hit(Unit attacker, Unit target) {
        if (target != null) {
            target.setHealth(target.getHealth() - attacker.getBaseAttack());
            if (target.getHealth() <= 0) {
                target.setAlive(false);
            }
        }
        return target;
    }

    static void program(Unit unit, Army allyArmy, Army enemyArmy, Attack attack) {
        unit.setProgram(new Program(unit, allyArmy, enemyArmy, null) {
            @Override
            public Unit attack() throws InterruptedException {
                return attack.run(unit);
            }
        });
    }

    static void attachLogger(SimulateBattleImpl battle, PrintBattleLog logger) throws ReflectiveOperationException {
        Field field = SimulateBattleImpl.class.getDeclaredField("printBattleLog");
        field.setAccessible(true);
        field.set(battle, logger);
    }

    @FunctionalInterface
    interface Attack {
        Unit run(Unit attacker) throws InterruptedException;
    }
}
