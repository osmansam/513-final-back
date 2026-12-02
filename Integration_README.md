# Running the backend and frontend together

The Java backend owns game rules and the last-three-moves history. React displays its snapshots and sends HTTP actions. Generated games have a hunter, an interceptor, a greedy pirate, and two sea monsters.

## Start on macOS or Linux

In the backend directory:

```bash
mvn package
java -jar target/columbus-adventure-backend.jar
```

In another terminal, in the frontend directory:

```bash
npm ci
npm run dev
```

Open http://127.0.0.1:5173. The backend uses http://127.0.0.1:8080. Keep both terminals running. Restart the backend after rebuilding the JAR to load code changes.

## Start in Windows PowerShell

Use the same backend commands above. Forward slashes also work in the JAR path. In the frontend directory use `npm.cmd ci` and `npm.cmd run dev` if the PowerShell execution policy prevents `npm` from running.

## Shared functional requirements

- Java and NanoHTTPD provide game state; React and TypeScript communicate with them using HTTP JSON.
- The map contains 40 islands, one treasure, three pirate strategies, and two bounded monster patrols.
- A successful move advances one full turn. A blocked move changes neither enemies nor history.
- Each snapshot includes at most three move summaries, newest first. The browser shows turn, direction, from, and to.
- Undo restores one saved turn, including enemy strategy memory and patrol headings, up to the last three moves. It works after a win or loss.
- Reset clears history only after a replacement game has been created successfully.

## HTTP actions

| Method and path | Result |
| --- | --- |
| `GET /api/health` | Server status. |
| `POST /api/games` | Create a voyage; optional JSON integer `seed`. |
| `GET /api/games/{id}` | Game snapshot including history. |
| `POST /api/games/{id}/moves` | Direction JSON; `APPLIED`, `BLOCKED`, or `GAME_OVER` plus snapshot. |
| `POST /api/games/{id}/undo` | Empty JSON object; `UNDONE` or `NO_HISTORY` plus snapshot. |
| `POST /api/games/{id}/reset` | Reset the voyage and clear history. |
| `DELETE /api/games/{id}` | Remove the voyage. |

## Consistency and testing

Session actions and returned snapshots are atomic. The frontend blocks actions while a request is pending or the current state is uncertain. After an interrupted action it reads the state instead of automatically repeating the action. Sessions and saved history are in memory and disappear on server restart.

Run `mvn test` in the backend. The two test classes are `ShipTest` and `GameSessionTest`; the latter checks bounded history and complete-state undo. There is no frontend automated test suite. Run `npm run build` for its TypeScript and production-build checks.

See each repository's README for its own requirements, source guide, and configuration.
