package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static programs.TestUnits.aliveCount;
import static programs.TestUnits.army;
import static programs.TestUnits.attachLogger;
import static programs.TestUnits.fighter;
import static programs.TestUnits.firstAlive;
import static programs.TestUnits.hit;
import static programs.TestUnits.program;

class SimulateBattleImplTest {

    private final List<String> log = new ArrayList<>();
    private final SimulateBattleImpl battle = new SimulateBattleImpl();

    @BeforeEach
    void setUpLogger() throws ReflectiveOperationException {
        attachLogger(battle, (attacker, target) ->
                log.add(attacker.getName() + ">" + (target == null ? "null" : target.getName())));
    }

    @Test
    void armiesAlternateAndGoStrongestFirst() throws InterruptedException {
        Army player = army(fighter("P1", 100, 1), fighter("P5", 100, 5), fighter("P3", 100, 3));
        Army computer = army(fighter("C2", 100, 2), fighter("C4", 100, 4));
        programAllNull(player, computer);

        battle.simulate(player, computer);

        assertEquals(List.of("P5>null", "C4>null", "P3>null", "C2>null", "P1>null"), log);
        assertTrue(player.getUnits().stream().allMatch(Unit::isAlive));
    }

    @Test
    void smallerArmyWaitsForTheRestOfTheRound() throws InterruptedException {
        Army player = army(fighter("P3", 100, 3), fighter("P2", 100, 2), fighter("P1", 100, 1));
        Army computer = army(fighter("C1", 1000, 1));
        programAllNull(player, computer);

        battle.simulate(player, computer);

        assertEquals(List.of("P3>null", "C1>null", "P2>null", "P1>null"), log);
    }

    @Test
    void equalAttackTieKeepsTheArmyOrder() throws InterruptedException {
        Army player = army(fighter("A", 100, 5), fighter("B", 100, 5), fighter("C", 100, 3));
        Army computer = army(fighter("D", 100, 5), fighter("E", 100, 5));
        programAllNull(player, computer);

        battle.simulate(player, computer);

        assertEquals(List.of("A>null", "D>null", "B>null", "E>null", "C>null"), log);
    }

    @Test
    void killedUnitIsRemovedBeforeItsTurnAndQueueMovesToTheNextUnit() throws InterruptedException {
        Unit p10 = fighter("P10", 100, 10);
        Unit p9 = fighter("P9", 100, 9);
        Unit c5 = fighter("C5", 5, 5);
        Unit c4 = fighter("C4", 5, 4);
        Army player = army(p10, p9);
        Army computer = army(c5, c4);
        hitFirstAlive(player, computer);
        hitFirstAlive(computer, player);

        battle.simulate(player, computer);

        // P10 kills C5 before C5's turn. The computer's next living unit C4 acts
        // immediately, not the next player unit. P9 then kills C4 and ends the fight.
        assertEquals(List.of("P10>C5", "C4>P10", "P9>C4"), log);
        assertEquals(96, p10.getHealth());
        assertFalse(c5.isAlive());
        assertFalse(c4.isAlive());
    }

    @Test
    void severalDeathsInOneRoundUpdateBothQueues() throws InterruptedException {
        Unit p10 = fighter("P10", 100, 10);
        Unit p8 = fighter("P8", 100, 8);
        Unit p1 = fighter("P1", 5, 1);
        Unit c7 = fighter("C7", 10, 7);
        Unit c6 = fighter("C6", 10, 6);
        Unit c100 = fighter("C100", 100, 1);
        Army player = army(p10, p8, p1);
        Army computer = army(c7, c6, c100);

        for (Unit unit : player.getUnits()) {
            program(unit, player, computer, self -> hit(self, firstAlive(computer)));
        }
        // C6 deliberately kills P1 before P1's first turn.
        program(c6, computer, player, self -> hit(self, p1));
        program(c100, computer, player, self -> hit(self, firstAlive(player)));
        program(c7, computer, player, self -> hit(self, firstAlive(player)));

        battle.simulate(player, computer);

        assertEquals(List.of("P10>C7", "C6>P1", "P8>C6", "C100>P10"), log.subList(0, 4));
        assertFalse(p1.isAlive());
        assertFalse(c7.isAlive());
        assertFalse(c6.isAlive());
        assertTrue(log.stream().noneMatch(entry -> entry.startsWith("C7>")));
        assertTrue(log.stream().noneMatch(entry -> entry.startsWith("P1>")));
    }

    @Test
    void battleEndsImmediatelyWhenTheLastEnemyDies() throws InterruptedException {
        Unit p9 = fighter("P9", 100, 9);
        Unit p1 = fighter("P1", 100, 1);
        Unit c1 = fighter("C1", 5, 1);
        Army player = army(p9, p1);
        Army computer = army(c1);
        hitFirstAlive(player, computer);
        hitFirstAlive(computer, player);

        battle.simulate(player, computer);

        assertEquals(List.of("P9>C1"), log);
        assertTrue(p1.isAlive());
        assertEquals(0, aliveCount(computer));
    }

    @Test
    void loggerReceivesNullAndSelfTargetsAndItsSideEffectsAreHonoured()
            throws ReflectiveOperationException, InterruptedException {
        Unit p1 = fighter("P1", 100, 10);
        Unit c1 = fighter("C1", 100, 1);
        Army player = army(p1);
        Army computer = army(c1);
        program(p1, player, computer, self -> self);
        program(c1, computer, player, self -> null);

        PrintBattleLog gameLikeLogger = (attacker, target) -> {
            log.add(attacker.getName() + ">" + (target == null ? "null" : target.getName()));
            if (target == attacker) {
                attacker.setAlive(false); // the real PrintBattleLogImpl does this via a UI runnable
            }
        };
        attachLogger(battle, gameLikeLogger);

        battle.simulate(player, computer);

        assertEquals(List.of("P1>P1"), log);
        assertFalse(p1.isAlive());
    }

    @Test
    void logsNullTargetsAndStopsWhenNoAttackMakesProgress() throws InterruptedException {
        Army player = army(fighter("P1", 100, 1), fighter("P2", 100, 2));
        Army computer = army(fighter("C1", 100, 1));
        for (Unit unit : player.getUnits()) {
            program(unit, player, computer, self -> null);
        }
        program(computer.getUnits().get(0), computer, player, self -> self);

        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> battle.simulate(player, computer));

        assertEquals(List.of("P2>null", "C1>C1", "P1>null"), log);
        assertTrue(player.getUnits().stream().allMatch(Unit::isAlive));
    }

    @Test
    void zeroDamageRoundAlsoTerminates() throws InterruptedException {
        Army player = army(fighter("P1", 100, 0));
        Army computer = army(fighter("C1", 100, 0));
        program(player.getUnits().get(0), player, computer, self -> hit(self, firstAlive(computer)));
        program(computer.getUnits().get(0), computer, player, self -> hit(self, firstAlive(player)));

        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> battle.simulate(player, computer));

        assertEquals(List.of("P1>C1", "C1>P1"), log);
        assertTrue(player.getUnits().get(0).isAlive());
        assertTrue(computer.getUnits().get(0).isAlive());
    }

    @Test
    void aRoundWithTemporaryDamageAndHealingIsNotTreatedAsIdle() throws InterruptedException {
        Unit p = fighter("P", 100, 10);
        Unit c = fighter("C", 20, 1);
        Army player = army(p);
        Army computer = army(c);
        int[] computerTurns = {0};

        program(p, player, computer, self -> hit(self, c));
        program(c, computer, player, self -> {
            computerTurns[0]++;
            if (computerTurns[0] == 1) {
                // The first round ends with exactly the same health it started
                // with, but damage and healing both happened during the round.
                c.setHealth(20);
            }
            return null;
        });

        battle.simulate(player, computer);

        assertEquals(List.of("P>C", "C>null", "P>C", "C>null", "P>C"), log);
        assertFalse(c.isAlive());
    }

    @Test
    void emptyOrDeadArmiesDoNotAttackOrLog() throws InterruptedException {
        Unit corpse = fighter("C1", 0, 1);
        corpse.setAlive(false);
        Army player = army(fighter("P1", 100, 1));
        Army empty = army();

        battle.simulate(player, empty);
        battle.simulate(empty, army(corpse));
        battle.simulate(empty, empty);

        assertTrue(log.isEmpty());
    }

    @Test
    void interruptedAttackIsPropagated() {
        Army player = army(fighter("P1", 100, 1));
        Army computer = army(fighter("C1", 100, 1));
        program(player.getUnits().get(0), player, computer, self -> {
            throw new InterruptedException("stop");
        });

        assertThrows(InterruptedException.class, () -> battle.simulate(player, computer));
        assertTrue(log.isEmpty());
    }

    @Test
    void simulationDoesNotRecalculateArmyPoints() throws InterruptedException {
        Army player = army(fighter("P9", 100, 9), fighter("P1", 100, 1));
        Army computer = army(fighter("C1", 5, 1));
        player.setPoints(1234);
        computer.setPoints(4321);
        hitFirstAlive(player, computer);
        hitFirstAlive(computer, player);

        battle.simulate(player, computer);

        assertEquals(1234, player.getPoints());
        assertEquals(4321, computer.getPoints());
    }

    @Test
    void handlesLargeArmiesWithinTimeLimit() throws ReflectiveOperationException {
        int size = 2500;
        List<Unit> playerUnits = new ArrayList<>(size);
        List<Unit> computerUnits = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            playerUnits.add(fighter("P" + i, 1, 1));
            computerUnits.add(fighter("C" + i, 1, 1));
        }
        Army player = army(playerUnits);
        Army computer = army(computerUnits);
        useQueueTargets(player, computer);
        useQueueTargets(computer, player);
        attachLogger(battle, (attacker, target) -> {
        });

        assertTimeoutPreemptively(Duration.ofSeconds(15), () -> battle.simulate(player, computer));

        assertEquals(1, aliveCount(player));
        assertEquals(0, aliveCount(computer));
    }

    private static void programAllNull(Army player, Army computer) {
        for (Unit unit : player.getUnits()) {
            program(unit, player, computer, self -> null);
        }
        for (Unit unit : computer.getUnits()) {
            program(unit, computer, player, self -> null);
        }
    }

    private static void hitFirstAlive(Army attackers, Army defenders) {
        for (Unit attacker : attackers.getUnits()) {
            program(attacker, attackers, defenders, self -> hit(self, firstAlive(defenders)));
        }
    }

    /** Programs that share an amortized O(1) pointer through the enemy list. */
    private static void useQueueTargets(Army attackers, Army defenders) {
        int[] index = {0};
        for (Unit attacker : attackers.getUnits()) {
            program(attacker, attackers, defenders, self -> {
                while (index[0] < defenders.getUnits().size()
                        && !defenders.getUnits().get(index[0]).isAlive()) {
                    index[0]++;
                }
                Unit target = index[0] < defenders.getUnits().size()
                        ? defenders.getUnits().get(index[0])
                        : null;
                return hit(self, target);
            });
        }
    }
}
