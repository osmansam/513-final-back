# Columbus Adventure backend

The backend is the authoritative game engine and HTTP API. It is written in
Java 21, uses NanoHTTPD for HTTP, and serializes its JSON API with Gson.

## Run and test

From this directory:

```powershell
mvn test
mvn package
java -jar target/columbus-adventure-backend.jar
```

The server listens on `http://127.0.0.1:8080` by default. In VS Code, open
`src/main/java/edu/iit/cs513/adventure/Application.java` and use **Run** or
**Debug** above `main`.

Optional environment variables:

| Variable          | Default                 | Description                      |
| ----------------- | ----------------------- | -------------------------------- |
| `HOST`            | `127.0.0.1`             | Server bind address.             |
| `PORT`            | `8080`                  | Server port, from 1 to 65535.    |
| `FRONTEND_ORIGIN` | `http://localhost:5173` | Allowed browser origin for CORS. |

Game sessions are in memory and are cleared when the backend stops.

## Functional requirements

- Generate a 20 by 20 map with 40 islands, one player, one treasure, three pirate ships, and two sea monsters on distinct water cells.
- Use a hunter with shortest-path pursuit, an interceptor with predictive pursuit, and a greedy pirate with larger-axis pursuit. Each type has its own factory and product.
- Apply one complete turn per successful player move. Blocked moves and moves after a win or loss do not advance the game or enter history.
- Keep the last three successful `MoveCommand` objects and their before-turn state in each session. Return their summaries newest first in every session snapshot.
- Undo one move at a time, at most three retained moves. Restore the player, all enemies, interceptor memory, monster headings, turn count, and game state. Undo remains available after a win or loss.
- Reset or create a new voyage with empty history. A failed reset must leave the current game and history intact.

## Non-functional requirements and constraints

Java owns all game state. Moves, undo, reset, and their returned snapshots are synchronized per session. Saved turn state is internal; the browser receives only immutable history summaries. Request bodies are validated and limited to 4096 bytes. A server restart clears sessions and history. JUnit tests remain focused on `Ship` and `GameSession`.

## HTTP API

| Method and path              | Request                         | Result                                                                                  |
| ---------------------------- | ------------------------------- | --------------------------------------------------------------------------------------- |
| `GET /api/health`            | None                            | Backend status.                                                                         |
| `POST /api/games`            | Optional `{"seed": 123}`        | Creates a game and returns its ID and snapshot.                                         |
| `GET /api/games/{id}`        | None                            | Current game snapshot.                                                                  |
| `POST /api/games/{id}/moves` | `{"direction":"NORTH"}`         | Move result and updated snapshot. Direction can be `NORTH`, `EAST`, `SOUTH`, or `WEST`. |
| `POST /api/games/{id}/undo` | Empty JSON object or empty body | Returns `UNDONE` and the restored snapshot, or `NO_HISTORY` without changing the game. |
| `POST /api/games/{id}/reset` | Empty JSON object or empty body | Recreates the game using its original seed, if any.                                     |
| `DELETE /api/games/{id}`     | None                            | Deletes the game session.                                                               |

Invalid JSON, directions, fields, and oversized request bodies receive explicit
HTTP errors. A blocked move does not advance the turn.

## Game model

`game/Game.java` creates a 20×20 map with 40 islands, three pirate ships, two sea
monsters, and a treasure. It ensures the initial entities are placed on
navigable water and the treasure is reachable. Optional seeds produce
reproducible maps.

After each valid player move, pirate ships react to the player's position and
sea monsters move within their inclusive patrol areas. A collision loses; safe
arrival at the treasure wins. Terminal games reject further moves, but a saved turn can still be undone.

### Map entities

- **Player ship:** Columbus's ship; movement is controlled by the frontend.
- **Treasure:** The destination required to win.
- **Islands:** Non-navigable terrain.
- **Hunter pirate:** Uses shortest-path pursuit around islands.
- **Interceptor pirate:** Predicts the player's recent direction and pursues a
  point ahead.
- **Greedy pirate:** Uses the larger-axis chase strategy, trying the other axis when blocked.
- **Standard pirate:** Available for custom games constructed directly; generated games use hunter, interceptor, and greedy products.
- **Sea monster:** Moves inside its bounded patrol area.

### Design patterns

- **Observer:** `Ship` notifies pirate observers of successful movement.
- **Factory Method:** Concrete pirate factories create specific pirate types.
- **Strategy:** Pirate movement policies can be changed independently.
- **Command:** `MoveCommand` encapsulates a player action. `GameSession` records the last three successful commands with before-turn state and restores that state for undo.
- **State:** `GameState` governs playing, won, and lost games.

## Source file guide

Production Java sources are under
`src/main/java/edu/iit/cs513/adventure/`.

| Project file | Responsibility                                                                    |
| ------------ | --------------------------------------------------------------------------------- |
| `pom.xml`    | Java version, dependencies, test/build plugins, and executable JAR configuration. |
| `.gitignore` | Excludes Maven build output and IDE-specific files.                               |

### Server and API

| File                    | Responsibility                                                 |
| ----------------------- | -------------------------------------------------------------- |
| `Application.java`      | Application entry point; starts the configured server.         |
| `AdventureServer.java`  | NanoHTTPD server, health check, CORS, and HTTP error boundary. |
| `ServerConfig.java`     | Reads and validates host, port, and frontend origin.           |
| `api/ApiException.java` | Expected API error and HTTP status.                            |
| `api/ApiResponses.java` | JSON, error, preflight, and method response helpers.           |
| `api/GameApi.java`      | HTTP route and method dispatch.                                |
| `api/GameService.java`  | In-memory game collection and lifecycle operations.            |
| `api/GameView.java`     | Game ID and snapshot response record.                          |
| `api/JsonRequest.java`  | Bounded JSON parsing and request validation.                   |

### Game model (`game/`)

| File                             | Responsibility                                                 |
| -------------------------------- | -------------------------------------------------------------- |
| `ActionResult.java`              | Move status and resulting snapshot.                            |
| `ActionStatus.java`              | Applied, blocked, or game-over status.                         |
| `Direction.java`                 | Cardinal movement directions.                                  |
| `Game.java`                      | Game state, map generation, entities, turns, and outcomes.     |
| `GameCommand.java`               | Interface for actions executed against a game.                 |
| `GreedyPirateFactory.java` | Factory for a pirate using larger-axis pursuit. |
| `GreedyPirateShip.java` | Greedy pirate product configured with `GreedyChaseStrategy`. |
| `MoveHistory.java` | Immutable public summary of a successful move: turn, direction, from, and to. |
| `GameSession.java`               | Synchronized game lifecycle, command execution, and reset.     |
| `GameSnapshot.java`              | Immutable API snapshot of map and game state.                  |
| `GameState.java`                 | Playing, won, and lost state behavior.                         |
| `GreedyChaseStrategy.java`       | Larger-axis chase with a fallback step.                        |
| `HunterPirateFactory.java`       | Creates hunter pirate ships.                                   |
| `HunterPirateShip.java`          | Pirate variant using shortest-path pursuit.                    |
| `InterceptorPirateFactory.java`  | Creates interceptor pirate ships.                              |
| `InterceptorPirateShip.java`     | Pirate variant using interception.                             |
| `InterceptStrategy.java`         | Predicts the player's recent travel direction.                 |
| `MonsterSnapshot.java`           | Immutable monster API data.                                    |
| `MonsterSpawn.java`              | Initial monster position and roaming bounds.                   |
| `MoveCommand.java`               | Command representing one move direction.                       |
| `OceanMap.java`                  | Immutable grid, island terrain, reachability, and pathfinding. |
| `PirateMovementStrategy.java`    | Pirate movement strategy interface.                            |
| `PirateShip.java`                | Observer pirate and strategy delegator.                        |
| `PirateShipFactory.java`         | Abstract pirate factory-method creator.                        |
| `PirateSnapshot.java`            | Immutable pirate API data.                                     |
| `PirateType.java`                | Pirate type values.                                            |
| `Position.java`                  | Immutable grid coordinate.                                     |
| `RoamingArea.java`               | Inclusive monster patrol bounds.                               |
| `SeaMonster.java`                | Monster patrol movement and bounds enforcement.                |
| `Ship.java`                      | Player ship movement and observer notifications.               |
| `ShortestPathChaseStrategy.java` | Shortest navigable route pursuit.                              |

### Test file guide

The assignment asks for JUnit tests covering two classes. We test `Ship` and
`GameSession` in `src/test/java/edu/iit/cs513/adventure/game/`.

| File                   | Coverage                                                                                                  |
| ---------------------- | --------------------------------------------------------------------------------------------------------- |
| `ShipTest.java`        | Four movement directions, map edges, islands, invalid starts, and observer notifications.                 |
| `GameSessionTest.java` | Command results, game-over behavior, resets, seeded games, independent sessions, and concurrent commands. |

There are 20 test methods and 28 test runs because the parameterized ship tests
run with several inputs. The session tests also check the third pirate, the three-move history limit, full-state undo and replay, undo after a win or loss, branching after undo, and clearing history on reset. Each test has a short comment explaining what it checks.

## Packages and build

Declared in `pom.xml`:

| Dependency                        | Version | Scope and purpose           |
| --------------------------------- | ------- | --------------------------- |
| `org.nanohttpd:nanohttpd`         | 2.3.1   | Runtime HTTP server.        |
| `com.google.code.gson:gson`       | 2.15.0  | Runtime JSON serialization. |
| `org.junit.jupiter:junit-jupiter` | 5.13.4  | Test scope.                 |

Maven Compiler Plugin 3.14.1 targets Java 21, Surefire 3.5.4 runs JUnit tests,
and Shade 3.6.1 creates the executable JAR.
