package edu.iit.cs513.adventure.game;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.function.Supplier;

/** Command invoker and owner of one game's lifecycle. Each operation returns an atomic snapshot. */
public final class GameSession {
    private static final int HISTORY_LIMIT = 3;
    private final Supplier<Game> gameFactory;
    private final Deque<CompletedMove> history = new ArrayDeque<>();
    private Game game;

    private record CompletedMove(MoveCommand command, Game.TurnState before, Position after) {
        MoveHistory summary() {
            return new MoveHistory(before.turnCount() + 1, command.direction(), before.playerPosition(), after);
        }
    }

    /** Ordinary sessions generate a fresh random layout on every reset. */
    public GameSession() {
        this(Game::newGame);
    }

    /** Seeded sessions reset to the same layout with fresh entities and strategy state. */
    public GameSession(long seed) {
        this(() -> Game.newGame(seed));
    }

    /** The factory supplies a new, unstarted game for each lifecycle. */
    GameSession(Supplier<Game> gameFactory) {
        this.gameFactory = Objects.requireNonNull(gameFactory);
        game = Objects.requireNonNull(gameFactory.get());
    }

    public synchronized GameSnapshot snapshot() {
        return game.snapshot(history.stream().map(CompletedMove::summary).toList());
    }

    public synchronized ActionResult execute(GameCommand command) {
        Objects.requireNonNull(command);
        ActionStatus status;
        if (game.getState() != GameState.PLAYING) {
            status = ActionStatus.GAME_OVER;
        } else {
            Game.TurnState before = game.saveTurnState();
            status = command.execute(game) ? ActionStatus.APPLIED : ActionStatus.BLOCKED;
            if (status == ActionStatus.APPLIED && command instanceof MoveCommand move) {
                history.addFirst(new CompletedMove(move, before, game.getPlayerPosition()));
                if (history.size() > HISTORY_LIMIT) history.removeLast();
            }
        }
        return new ActionResult(status, snapshot());
    }

    /** Undo also works after a win or loss; it restores a turn instead of running movement rules. */
    public synchronized ActionResult undo() {
        if (history.isEmpty()) return new ActionResult(ActionStatus.NO_HISTORY, snapshot());
        game.restoreTurnState(history.removeFirst().before());
        return new ActionResult(ActionStatus.UNDONE, snapshot());
    }

    public synchronized GameSnapshot reset() {
        // Build before replacing so a creation failure preserves the existing game.
        game = Objects.requireNonNull(gameFactory.get());
        history.clear();
        return snapshot();
    }
}
