# Columbus Adventure

A turn-based ocean exploration game. Sail Columbus's ship around islands, reach
the treasure, and avoid the pirate ships and sea monsters that move after each
successful turn.

The application separates the game into a Java HTTP backend and a React
TypeScript frontend. The backend owns the authoritative game state; the browser
requests snapshots and submits player actions over HTTP.

## Project layout

```text
FinalProject/
├── README.md
├── 513-final-back/   Java 21, Maven, NanoHTTPD backend
└── 513-final-front/  React, TypeScript, Vite frontend
```

The backend and frontend are maintained in separate Git repositories. This
workspace-level README documents both projects. Each repository also has its
own README: [`513-final-back/README.md`](./513-final-back/README.md) and
[`513-final-front/README.md`](./513-final-front/README.md).

## Requirements

- JDK 21 or later and Maven 3.10 or later
- Node.js and npm
- Windows PowerShell or Command Prompt

### Configure the current PowerShell session

If PowerShell cannot find `npm.cmd`, add the standard Node.js installation
directory to the current session's `PATH`:

```powershell
$env:Path = "C:\Program Files\nodejs;$env:Path"
```

If Node.js is installed elsewhere, substitute its installation directory.

## Run the application

Start the backend in one terminal:

```powershell
Set-Location "C:\NIU\Fall 2026\CSCI 513\Eclipse-workspace\FinalProject\513-final-back"
mvn test
mvn package
java -jar target\columbus-adventure-backend.jar
```

The backend listens on `http://127.0.0.1:8080` by default. Keep that terminal
running.

In another PowerShell terminal, start the frontend:

```powershell
$env:Path = "C:\Program Files\nodejs;$env:Path"
Set-Location "C:\NIU\Fall 2026\CSCI 513\Eclipse-workspace\FinalProject\513-final-front"
npm.cmd ci
npm.cmd run dev
```

Open `http://127.0.0.1:5173`. Vite proxies `/api` requests to the local backend.
The first `npm.cmd ci` installs the exact dependencies from `package-lock.json`;
it only needs to be repeated after dependencies change or `node_modules` is
removed.

To run the backend from VS Code, open
`513-final-back/src/main/java/edu/iit/cs513/adventure/Application.java` and use
the **Run** or **Debug** action above `main`. The backend is an HTTP server; it
does not prompt for console input.

## Game rules and map legend

New games use a 20-column by 20-row ocean map with islands, a treasure, two
pirate ships, and two sea monsters. Leaving the seed blank creates a random
layout. Entering the same seed creates the same layout and allows a voyage to be
replayed.

- Use the arrow keys, **WASD**, or the on-screen direction buttons to sail one
  cell per move.
- Water cells are navigable. Islands and the edge of the map block movement.
- A blocked move does not advance the turn or move enemies.
- After a successful move, pirates respond to Columbus's ship and sea monsters
  patrol their assigned areas. Collision with an enemy ends the voyage in a
  loss. Reaching the treasure without being caught wins.
- A finished voyage cannot be moved again. Reset replays a seeded layout or
  generates a new layout for an unseeded voyage.

The chart uses lettered columns and numbered rows. Coordinates start at `A1` in
the top-left; columns increase eastward and rows increase southward.

| Chart symbol | Meaning |
| --- | --- |
| Blue ship marked **YOU** | Columbus's player-controlled ship. |
| Amber treasure chest | The goal. Reach this cell safely to win. |
| Green island | Land; ships cannot enter this cell. |
| Red pirate ship marked **H** | Hunter pirate. It follows a shortest navigable route toward the player. |
| Orange pirate ship marked **I** | Interceptor pirate. It tries to move toward a point ahead of the player's recent direction of travel. |
| Red pirate ship without a letter | Standard pirate symbol, available for standard pirate snapshots; generated games use the hunter and interceptor types. |
| Purple sea monster | A roaming enemy. It patrols within its own bounded area and can capture the player's ship. |
| Dashed purple rectangle | A sea monster's patrol bounds. Toggle **Show monster patrol areas** to hide or show these areas. |
| Pale blue grid | Navigable ocean, unless a cell is occupied by another symbol. |

The chart legend and the voyage details list entity names and coordinates, so
the map is not the only way to identify an entity.

## Architecture and HTTP API

### Backend

The Java backend uses NanoHTTPD to expose JSON endpoints. It validates requests,
manages independent game sessions in memory, and returns a snapshot after game
actions.

| Method and path | Purpose |
| --- | --- |
| `GET /api/health` | Check whether the backend is responding. |
| `POST /api/games` | Create a game. The JSON body may include an integer `seed`. |
| `GET /api/games/{id}` | Retrieve a game's current snapshot. |
| `POST /api/games/{id}/moves` | Move one cell. Body: `{"direction":"NORTH"}` (also `EAST`, `SOUTH`, or `WEST`). |
| `POST /api/games/{id}/reset` | Reset a game. |
| `DELETE /api/games/{id}` | Delete a game session. |

Game sessions are held in memory; restarting the backend clears them. The
backend defaults to `HOST=127.0.0.1`, `PORT=8080`, and
`FRONTEND_ORIGIN=http://localhost:5173`. Set these environment variables to
change the bind address, port, or allowed browser origin.

### Frontend

React renders the welcome screen, scrollable chart, movement controls, status,
and win/loss dialogs. TypeScript API types mirror the backend's JSON response
shape. The frontend does not calculate authoritative movement or outcomes; it
sends actions to the backend and renders the returned snapshot.

The Vite development server proxies `/api` to `http://127.0.0.1:8080`. For a
different backend, `API_PROXY_TARGET` can be set for the Vite proxy. The API
client can also use `VITE_API_BASE_URL` when connecting directly to a backend.
See `513-final-front/.env.example`.

## Design patterns

The game uses the following five patterns:

1. **Observer:** `Ship` notifies pirate ships after it moves; each `PirateShip`
   responds to the new player position.
2. **Factory Method:** `PirateShipFactory` and its concrete factories create
   different pirate ship types.
3. **Strategy:** `PirateMovementStrategy` lets pirate types use different
   movement policies, such as shortest-path pursuit and interception.
4. **Command:** `MoveCommand` represents a movement action; `GameSession`
   executes it and returns the resulting status and snapshot.
5. **State:** `GameState` distinguishes a playing game from won and lost games,
   and prevents actions from advancing a finished voyage.

## Packages and tools

### Backend (`513-final-back/pom.xml`)

**Runtime dependencies**

| Package | Version | Use |
| --- | --- | --- |
| NanoHTTPD (`org.nanohttpd:nanohttpd`) | 2.3.1 | Embedded HTTP server. |
| Gson (`com.google.code.gson:gson`) | 2.15.0 | JSON request/response serialization. |

**Test dependency**

| Package | Version | Use |
| --- | --- | --- |
| JUnit Jupiter (`org.junit.jupiter:junit-jupiter`) | 5.13.4 | Java unit and integration tests. |

**Build plugins:** Maven Compiler Plugin 3.14.1 targets Java 21; Surefire 3.5.4
runs tests; Shade 3.6.1 packages dependencies and the application main class
into `target/columbus-adventure-backend.jar`.

Run backend tests from `513-final-back` with `mvn test`.

### Frontend (`513-final-front/package.json`)

**Runtime dependencies:** React 19.3.1 and React DOM 19.3.1 provide the UI and
browser rendering.

**Development and test dependencies:**

| Package | Version | Use |
| --- | --- | --- |
| TypeScript | 7.0.2 | Static type checking. |
| Vite | 8.3.8 | Development server and production bundler. |
| `@vitejs/plugin-react` | 6.3.0 | React support for Vite. |
| Tailwind CSS | 4.3.5 | Utility-first styling. |
| `@tailwindcss/vite` | 4.3.5 | Tailwind integration for Vite. |
| Vitest | 5.1.0 | Frontend unit and integration test runner. |
| `jsdom` | 29.1.1 | Browser-like DOM for component tests. |
| `@testing-library/react` | 16.3.3 | React component rendering and interaction tests. |
| `@testing-library/jest-dom` | 7.0.1 | DOM assertions for tests. |
| `@types/react`, `@types/react-dom`, `@types/node` | 19.3.0, 19.3.0, 26.6.6 | TypeScript declarations for React, React DOM, and Node.js. |

TypeScript and the test tools are installed locally; a global TypeScript
installation is not required.

## Commands and tests

Run these commands from `513-final-front` in PowerShell:

```powershell
npm.cmd run build
npm.cmd test
npm.cmd run test:integration
```

The build type-checks the app and creates production assets in `dist`. Unit
tests run in Vitest. Integration tests start the packaged backend and Vite
server, so first run `mvn package` from `513-final-back`.

Available frontend scripts:

| Command | Purpose |
| --- | --- |
| `npm.cmd run dev` | Start the Vite development server on `127.0.0.1:5173`. |
| `npm.cmd run build` | Type-check and create production assets. |
| `npm.cmd run preview` | Preview the production build on `127.0.0.1:4173`. |
| `npm.cmd test` | Run frontend unit tests once. |
| `npm.cmd run test:watch` | Run Vitest in watch mode. |
| `npm.cmd run test:integration` | Exercise the frontend against a real local backend and Vite server. |

## Backend source guide

All backend production code is under
`513-final-back/src/main/java/edu/iit/cs513/adventure/`.

| Project file | Responsibility |
| --- | --- |
| `513-final-back/pom.xml` | Java version, Maven dependencies, test/build plugins, and executable JAR configuration. |
| `513-final-back/.gitignore` | Excludes Maven build output and IDE-specific files. |

### Server and configuration

| File | Responsibility |
| --- | --- |
| `Application.java` | Application entry point; reads configuration and starts the HTTP server. |
| `AdventureServer.java` | NanoHTTPD server boundary; handles health checks, CORS headers, and API error responses. |
| `ServerConfig.java` | Reads and validates the server host, port, and frontend origin. |

### HTTP API (`api/`)

| File | Responsibility |
| --- | --- |
| `ApiException.java` | Represents an expected API error with an HTTP status. |
| `ApiResponses.java` | Creates JSON, error, no-content, preflight, and method-not-allowed responses. |
| `GameApi.java` | Maps HTTP paths and methods to game-service operations. |
| `GameService.java` | Creates, looks up, moves, resets, and deletes in-memory game sessions. |
| `GameView.java` | JSON response containing a game ID and its snapshot. |
| `JsonRequest.java` | Reads and validates bounded JSON request bodies, seeds, and directions. |

### Game model and behavior (`game/`)

| File | Responsibility |
| --- | --- |
| `ActionResult.java` | A move's status and the resulting game snapshot. |
| `ActionStatus.java` | Distinguishes applied, blocked, and already-finished actions. |
| `Direction.java` | Four cardinal movement directions. |
| `Game.java` | Owns map, ships, monsters, treasure, turns, game outcomes, and seeded/random layout generation. |
| `GameCommand.java` | Interface for actions executed against a game. |
| `GameSession.java` | Synchronized lifecycle and command invoker for one game; supports reset and deterministic seeds. |
| `GameSnapshot.java` | Immutable API view of the current game. |
| `GameState.java` | Playing, won, and lost states; only the playing state advances turns. |
| `GreedyChaseStrategy.java` | Larger-axis pirate chase strategy with an alternate-step fallback; used by directly constructed standard pirates. |
| `HunterPirateFactory.java` | Creates hunter pirate ships. |
| `HunterPirateShip.java` | Pirate variant using shortest-path pursuit. |
| `InterceptorPirateFactory.java` | Creates interceptor pirate ships. |
| `InterceptorPirateShip.java` | Pirate variant using the interception strategy. |
| `InterceptStrategy.java` | Predicts the player's recent heading and pursues a point ahead. |
| `MonsterSnapshot.java` | Immutable monster ID, position, and patrol-area data. |
| `MonsterSpawn.java` | Immutable initial monster position and patrol-area data. |
| `MoveCommand.java` | Command representing one directional move. |
| `OceanMap.java` | Immutable grid and island terrain; validates navigation and finds reachable/shortest paths. |
| `PirateMovementStrategy.java` | Interface for interchangeable pirate movement algorithms. |
| `PirateShip.java` | Observer pirate that reacts to the player's ship and delegates movement to a strategy. |
| `PirateShipFactory.java` | Abstract factory-method creator for pirate ships. |
| `PirateSnapshot.java` | Immutable pirate ID, type, and position data. |
| `PirateType.java` | Pirate type values used in game snapshots and the frontend. |
| `Position.java` | Immutable grid coordinates. |
| `RoamingArea.java` | Inclusive rectangular bounds for a sea monster patrol. |
| `SeaMonster.java` | Monster movement constrained to navigable cells inside its patrol area. |
| `Ship.java` | Player ship; rejects blocked moves and notifies observers after successful movement. |
| `ShortestPathChaseStrategy.java` | Chooses a step along a shortest navigable route to the player. |

### Backend tests

Tests are under `513-final-back/src/test/java/edu/iit/cs513/adventure/`.

| File | Coverage |
| --- | --- |
| `AdventureServerTest.java` | Health endpoint, unknown routes, CORS, and HTTP method handling. |
| `GameApiTest.java` | Game creation, moves, reset/delete, validation, and API responses. |
| `GameIntegrationTest.java` | Complete HTTP voyages, concurrency, reset, and server isolation. |
| `HttpRequestValidationTest.java` | Request size, content length, UTF-8/JSON parsing, timeouts, and connection handling. |
| `ServerConfigTest.java` | Default/overridden settings, valid origins, and invalid ports/configuration. |
| `game/GameMonsterTest.java` | Monster turns, capture outcomes, terminal behavior, and spawn validation. |
| `game/GameOutcomeTest.java` | Win/loss rules, blocked moves, reachable treasure, and terminal states. |
| `game/GameSessionTest.java` | Command execution, reset, seeds, independent sessions, and concurrency. |
| `game/GameSnapshotTest.java` | Snapshot contents, immutable copies, stable IDs, and entity ordering. |
| `game/GameTest.java` | Generated layouts, observers, seeds, and valid/distinct spawns. |
| `game/MoveCommandTest.java` | Directional command execution and blocked/terminal game behavior. |
| `game/OceanMapTest.java` | Map dimensions, island bounds, and immutable terrain. |
| `game/PirateFactoryTest.java` | Factory-created pirate behavior and safe movement. |
| `game/PirateShipTest.java` | Observer-driven greedy movement, blocked movement, capture, and spawn validation. |
| `game/PirateStrategyTest.java` | Shortest-path pursuit and interceptor prediction edge cases. |
| `game/SeaMonsterTest.java` | Patrol movement, obstacle handling, trapped monsters, and bounds validation. |
| `game/ShipTest.java` | Player movement, map boundaries, observer notifications, and spawn validation. |

## Frontend source guide

All frontend application code is under `513-final-front/src/`.

### Application and API

| File | Responsibility |
| --- | --- |
| `main.tsx` | Mounts the React application and loads global styles. |
| `App.tsx` | Top-level screen selection, game dialogs, and game lifecycle controls. |
| `index.css` | Global base styles, Tailwind import, buttons, and reduced-motion behavior. |
| `api/client.ts` | HTTP client, timeout/cancellation handling, and game API methods. |
| `api/types.ts` | TypeScript definitions for API payloads, entities, actions, and states. |

### Components (`components/`)

| File | Responsibility |
| --- | --- |
| `WelcomeScreen.tsx` | Server connection status, optional seed input, and instructions. |
| `GameChart.tsx` | Chart layout, legend, voyage details, enemy locations, and controls. |
| `OceanMap.tsx` | Accessible SVG grid, map entities, coordinates, and monster patrol overlays. |
| `MapSymbol.tsx` | SVG artwork, accessible labels, colors, and pirate-type symbol selection. |
| `MovementControls.tsx` | Direction buttons, keyboard controls, status feedback, and refresh action. |
| `Dialog.tsx` | Accessible modal dialog used for confirmation and game results. |

### Hooks (`hooks/`)

| File | Responsibility |
| --- | --- |
| `useGameChart.ts` | Game creation, movement, reset, synchronization, cancellation, and cleanup. |
| `useServerConnection.ts` | Checks backend health and exposes connection/reconnect state. |
| `useMovementKeys.ts` | Maps arrow keys and WASD to moves while respecting focus and dialog state. |
| `useChartViewport.ts` | Keeps the player's column visible in the horizontally scrollable chart. |

### Game/UI helpers (`game/`)

| File | Responsibility |
| --- | --- |
| `chartGeometry.ts` | SVG map-cell and margin dimensions. |
| `coordinates.ts` | Converts zero-based grid coordinates to chart labels such as `A1`. |
| `seed.ts` | Validates an optional integer seed entered in the welcome screen. |

### Frontend tests and fixtures

| File | Responsibility |
| --- | --- |
| `test/setup.ts` | Shared Vitest and DOM test setup. |
| `test/chartFixture.ts` | Reusable game snapshot for frontend tests. |
| `App.test.tsx` | Welcome screen, app-level requests, and error/retry behavior. |
| `Voyage.test.tsx` | Game lifecycle and win/loss result dialogs. |
| `Movement.test.tsx` | Movement controls, backend responses, and synchronization behavior. |
| `api/client.test.ts` | API request construction, errors, and cancellation behavior. |
| `game/seed.test.ts` | Seed parsing and validation. |
| `components/ChartViewport.test.tsx` | Scroll-follow behavior for the player ship. |
| `components/Dialog.test.tsx` | Dialog behavior and accessibility interactions. |
| `components/GameChart.test.tsx` | Chart details, controls, legend, and status rendering. |
| `components/MovementControls.test.tsx` | Direction button and keyboard interactions. |
| `components/OceanMap.test.tsx` | Map symbols, coordinates, collisions, and patrol-area display. |

### Frontend configuration and HTTP integration tests

| File | Responsibility |
| --- | --- |
| `.gitignore` | Excludes installed dependencies, build/test output, and local environment files. |
| `index.html` | Browser document shell and React entry point. |
| `package.json` | Frontend dependencies and npm scripts. |
| `package-lock.json` | Exact dependency versions for reproducible npm installs. |
| `tsconfig.json` | Strict TypeScript compiler settings and included source files. |
| `vite.config.ts` | React/Tailwind plugins, API proxy, and unit-test configuration. |
| `vitest.integration.config.ts` | Configuration for real-server integration tests. |
| `.env.example` | Example API base URL and backend proxy target settings. |
| `integration/servers.ts` | Starts and stops temporary local backend and Vite servers for tests. |
| `integration/voyage.test.tsx` | Tests complete browser-to-backend voyages over HTTP. |
