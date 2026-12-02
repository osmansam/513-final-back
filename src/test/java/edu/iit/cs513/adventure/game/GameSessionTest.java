package edu.iit.cs513.adventure.game;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class GameSessionTest {
    // Checks that generated games include a different pirate for each movement strategy.
    @Test
    void generatedGamesHaveHunterInterceptorAndGreedyPirates() {
        GameSnapshot snapshot = new GameSession(513).snapshot();

        assertEquals(List.of("HUNTER", "INTERCEPTOR", "GREEDY"),
                snapshot.pirates().stream().map(pirate -> pirate.type().name()).toList());
        assertEquals(3, snapshot.pirates().stream().map(PirateSnapshot::position).distinct().count());
    }

    // Checks that a successful command returns APPLIED and the resulting player position and turn.
    @Test
    void appliedMoveReturnsTheResultingSnapshot() {
        GameSession session = new GameSession(GameSessionTest::openGame);

        ActionResult result = session.execute(new MoveCommand(Direction.EAST));

        assertEquals(ActionStatus.APPLIED, result.status());
        assertEquals(new Position(1, 0), result.snapshot().player());
        assertEquals(1, result.snapshot().turnCount());
        assertEquals(session.snapshot(), result.snapshot());
    }

    // Checks that a blocked command returns BLOCKED with the original snapshot.
    @Test
    void blockedMoveHasADistinctStatusAndLeavesTheSnapshotUnchanged() {
        GameSession session = new GameSession(GameSessionTest::openGame);
        GameSnapshot before = session.snapshot();

        ActionResult result = session.execute(new MoveCommand(Direction.NORTH));

        assertEquals(ActionStatus.BLOCKED, result.status());
        assertEquals(before, result.snapshot());
    }

    // Checks that commands after a win return GAME_OVER and that reset allows play again.
    @Test
    void rejectsFurtherCommandsAfterWinning() {
        GameSession session = new GameSession(() -> new Game(new OceanMap(2, 1, Set.of()),
                new Position(0, 0), List.of(), new Position(1, 0)));

        ActionResult win = session.execute(new MoveCommand(Direction.EAST));
        ActionResult rejected = session.execute(new MoveCommand(Direction.WEST));

        assertEquals(ActionStatus.APPLIED, win.status());
        assertEquals(GameState.WON, win.snapshot().state());
        assertEquals(ActionStatus.GAME_OVER, rejected.status());
        assertEquals(win.snapshot(), rejected.snapshot());
        assertEquals(new Position(0, 0), session.reset().player());
        assertEquals(GameState.WON, session.execute(new MoveCommand(Direction.EAST)).snapshot().state());
    }

    // Checks that resetting after a loss restores the initial enemies and turn count.
    @Test
    void resettingALostGameRestoresEnemiesAndClearsTheTurnCount() {
        GameSession session = new GameSession(() -> new Game(new OceanMap(5, 3, Set.of()),
                new Position(0, 0), List.of(new Position(2, 0)), new Position(4, 2),
                List.of(new MonsterSpawn(new Position(2, 2), new RoamingArea(1, 1, 3, 2)))));
        GameSnapshot initial = session.snapshot();
        ActionResult loss = session.execute(new MoveCommand(Direction.EAST));
        assertEquals(GameState.LOST, loss.snapshot().state());
        assertEquals(ActionStatus.GAME_OVER, session.execute(new MoveCommand(Direction.SOUTH)).status());

        assertEquals(initial, session.reset());
        ActionResult nextLoss = session.execute(new MoveCommand(Direction.EAST));
        assertEquals(loss, nextLoss);
    }

    // Checks that resetting an active voyage restores its initial playing state.
    @Test
    void resettingAnActiveGameRestoresItsStartingState() {
        GameSession session = new GameSession(GameSessionTest::openGame);
        GameSnapshot initial = session.snapshot();
        session.execute(new MoveCommand(Direction.EAST));

        assertEquals(initial, session.reset());
        assertEquals(0, session.snapshot().turnCount());
        assertEquals(GameState.PLAYING, session.snapshot().state());
    }

    // Checks that resetting a seeded session recreates the same initial layout.
    @Test
    void seededSessionsReplayTheSameInitialLayoutOnReset() {
        GameSession session = new GameSession(513);
        GameSnapshot initial = session.snapshot();
        boolean moved = false;
        for (Direction direction : Direction.values()) {
            if (session.execute(new MoveCommand(direction)).status() == ActionStatus.APPLIED) {
                moved = true;
                break;
            }
        }

        assertTrue(moved);
        assertEquals(initial, session.reset());
        assertEquals(initial, new GameSession(513).snapshot());
    }

    // Checks that each reset asks the configured factory for a new game.
    @Test
    void eachResetCreatesTheNextGameFromTheConfiguredFactory() {
        AtomicInteger starts = new AtomicInteger();
        GameSession session = new GameSession(() -> new Game(new OceanMap(4, 2, Set.of()),
                new Position(starts.getAndIncrement(), 0), List.of(), new Position(3, 1)));

        assertEquals(new Position(0, 0), session.snapshot().player());
        assertEquals(new Position(1, 0), session.reset().player());
        assertEquals(new Position(2, 0), session.reset().player());
    }

    // Checks that a failed reset keeps the current game and its progress.
    @Test
    void failedResetPreservesTheCurrentGame() {
        AtomicInteger creations = new AtomicInteger();
        GameSession session = new GameSession(() -> {
            if (creations.getAndIncrement() > 0) {
                throw new IllegalStateException("Cannot create a new game");
            }
            return openGame();
        });
        session.execute(new MoveCommand(Direction.EAST));
        GameSnapshot before = session.snapshot();

        assertThrows(IllegalStateException.class, session::reset);
        assertEquals(before, session.snapshot());
    }

    // Checks that moving or resetting one session does not affect another.
    @Test
    void differentSessionsOwnIndependentGames() {
        GameSession first = new GameSession(GameSessionTest::openGame);
        GameSession second = new GameSession(GameSessionTest::openGame);

        first.execute(new MoveCommand(Direction.EAST));

        assertEquals(new Position(0, 0), second.snapshot().player());
        assertEquals(0, second.snapshot().turnCount());
        first.reset();
        assertEquals(second.snapshot(), first.snapshot());
    }

    // Checks that 80 simultaneous commands produce 80 distinct turns without losing updates.
    @Test
    void concurrentCommandsReturnSeparateCompleteTurnsWithoutLostUpdates() throws Exception {
        GameSession session = new GameSession(() -> new Game(new OceanMap(100, 1, Set.of()),
                new Position(0, 0), List.of(), new Position(99, 0)));
        List<Callable<ActionResult>> commands = new ArrayList<>();
        for (int index = 0; index < 80; index++) {
            commands.add(() -> session.execute(new MoveCommand(Direction.EAST)));
        }
        Set<Integer> turns = new HashSet<>();
        try (var executor = Executors.newFixedThreadPool(8)) {
            for (var future : executor.invokeAll(commands, 5, TimeUnit.SECONDS)) {
                ActionResult result = future.get();
                assertEquals(ActionStatus.APPLIED, result.status());
                assertEquals(result.snapshot().turnCount(), result.snapshot().player().x());
                turns.add(result.snapshot().turnCount());
            }
        }

        assertEquals(80, turns.size());
        assertEquals(80, session.snapshot().turnCount());
        assertEquals(new Position(80, 0), session.snapshot().player());
    }

    // Checks that only three successful moves can be undone and blocked moves use no history slot.
    @Test
    void keepsOnlyThreeSuccessfulMovesAndUndoesThemOneAtATime() {
        GameSession session = new GameSession(() -> new Game(new OceanMap(20, 2, Set.of()),
                new Position(0, 0), List.of(), new Position(19, 1)));
        assertEquals(ActionStatus.NO_HISTORY, session.undo().status());
        for (int turn = 0; turn < 4; turn++) {
            session.execute(new MoveCommand(Direction.EAST));
        }
        GameSnapshot beforeBlocked = session.snapshot();
        assertEquals(List.of(4, 3, 2), beforeBlocked.history().stream().map(MoveHistory::turn).toList());
        assertEquals(new Position(3, 0), beforeBlocked.history().getFirst().from());
        assertEquals(new Position(4, 0), beforeBlocked.history().getFirst().to());
        assertThrows(UnsupportedOperationException.class, () -> beforeBlocked.history().clear());
        assertEquals(ActionStatus.BLOCKED, session.execute(new MoveCommand(Direction.NORTH)).status());
        assertEquals(beforeBlocked, session.snapshot());

        for (int turn = 3; turn >= 1; turn--) {
            ActionResult undo = session.undo();
            assertEquals(ActionStatus.UNDONE, undo.status());
            assertEquals(turn, undo.snapshot().turnCount());
            assertEquals(new Position(turn, 0), undo.snapshot().player());
        }
        assertTrue(session.snapshot().history().isEmpty());
        assertEquals(ActionStatus.NO_HISTORY, session.undo().status());
        assertEquals(1, session.snapshot().turnCount());
    }

    // Checks that undo restores enemies and their hidden movement state so replaying a turn is identical.
    @Test
    void undoRestoresEnemyStateAndReplaysTheSameTurn() {
        GameSession session = new GameSession(513);
        Direction last = null;
        GameSnapshot beforeLast = null;
        for (int turn = 0; turn < 3; turn++) {
            boolean found = false;
            for (Direction direction : Direction.values()) {
                GameSnapshot before = session.snapshot();
                ActionResult move = session.execute(new MoveCommand(direction));
                if (move.status() == ActionStatus.BLOCKED) continue;
                if (move.snapshot().state() != GameState.PLAYING) {
                    session.undo();
                    continue;
                }
                beforeLast = before;
                last = direction;
                found = true;
                break;
            }
            assertTrue(found, "The seeded fixture needs a safe next move");
        }
        GameSnapshot afterLast = session.snapshot();

        assertEquals(beforeLast, session.undo().snapshot());
        assertEquals(afterLast, session.execute(new MoveCommand(last)).snapshot());
    }

    // Checks that undo reopens both won and lost games and restores the complete previous turn.
    @Test
    void undoWorksAfterWinningAndAfterBeingCaught() {
        List<GameSession> sessions = List.of(
                new GameSession(() -> new Game(new OceanMap(2, 1, Set.of()),
                        new Position(0, 0), List.of(), new Position(1, 0))),
                new GameSession(() -> new Game(new OceanMap(5, 3, Set.of()),
                        new Position(0, 0), List.of(new Position(2, 0)), new Position(4, 2))));
        for (GameSession session : sessions) {
            GameSnapshot before = session.snapshot();
            ActionResult end = session.execute(new MoveCommand(Direction.EAST));
            assertNotEquals(GameState.PLAYING, end.snapshot().state());
            assertEquals(ActionStatus.GAME_OVER, session.execute(new MoveCommand(Direction.WEST)).status());

            assertEquals(ActionStatus.UNDONE, session.undo().status());
            assertEquals(before, session.snapshot());
            assertEquals(end, session.execute(new MoveCommand(Direction.EAST)));
        }
    }

    // Checks that a new move replaces the undone branch and reset removes every saved turn.
    @Test
    void movingAfterUndoCreatesANewBranchAndResetClearsHistory() {
        GameSession session = new GameSession(GameSessionTest::openGame);
        GameSnapshot initial = session.snapshot();
        session.execute(new MoveCommand(Direction.EAST));
        session.execute(new MoveCommand(Direction.EAST));
        session.undo();
        session.execute(new MoveCommand(Direction.SOUTH));

        assertEquals(List.of(Direction.SOUTH, Direction.EAST),
                session.snapshot().history().stream().map(MoveHistory::direction).toList());
        assertEquals(initial, session.reset());
        assertEquals(ActionStatus.NO_HISTORY, session.undo().status());
    }

    private static Game openGame() {
        return new Game(new OceanMap(5, 3, Set.of()), new Position(0, 0), List.of(), new Position(4, 2));
    }
}
