# Electronic Warfare

**A two-player digital card game built from scratch in Java 21 with [libGDX](https://libgdx.com/).**

> **Status: in active development (since July 2026).** The rules engine and server are the current focus; game screens and online play are next.

Electronic Warfare is a strategy card game I designed myself. It will be an online, two-player, tactical card game focused on building production and deploying units across five lanes. This repository is the digital version: a full rules engine that enforces the game's rulebook, plus a server and client to play it.

> For those who know it, this is a Yu-Gi-Oh!-style high-interaction card game with slight economic development, played on a small simultaneous-resolution tactical battlefield rather than a conventional card-game board.

---

## What's built so far

- **Rules engine.** Moves a match through phases and timing points, and resolves card effects, targets and conditions. It also handles continuous effects that can trigger further effects, with a depth limit so they can't loop forever.
- **Card definitions vs. card instances.** A `CardDefinition` describes what a card *is*. A `CardInstance` is that card in a live match, holding its current health, modifiers and choices. The same card data can be reused across any number of games.
- **Hidden information.** Each player gets their own `FullGameStateView` of the game, so they only see their own hand while the opponent's cards show as hidden. An admin view sees everything.
- **Event log.** Every change to the game state is recorded as a `GameEvent`, filtered per viewer just like the game state.
- **Server and rooms.** The server has a matchmaking queue that pairs players into match rooms. Rooms support spectators.
- **Interchangeable controllers.** Every decision in a match goes through a `Controller` interface, so a human, a network client,  or the `RandomControllerInstance` can play. The random controller will be able to run test matches with no human input. 

## Architecture

![Architecture diagram](https://github.com/JuhJuhJai/electronic-warfare/blob/main/architecture.png)

| Package | Responsibility |
|---|---|
| `com.badlogic.ew` | libGDX client: main menu, login and game screens |
| `ew.server` | Server, matchmaking, match rooms and player controllers |
| `ew.engine.resolver` | The `Engine`: applies the rules, plus the event log and player views |
| `ew.engine.board` | Live game state: field, zones, commanders, piles and LivingObject |
| `ew.engine.cards` | Card definitions and the Condition / Effect / Effect Change system |
| `ew.playerData` | A player's commander, decks and card collection |

**Only the `Engine` enforces rules.** `GameState` (in board) holds data with no legality checks, which keeps the game logic in one place.

## Roadmap

- [x] Game state model (field, zones, piles, cards, commanders)
- [x] Card effect, condition and target system
- [x] Match resolution skeleton (phases and timing points)
- [x] Per-player views and event log
- [x] Server, rooms and controller interface
- [ ] Finish match resolution and choice generation (Game able to be played)
- [ ] Unit tests for the engine
- [ ] Game screens (board, hand, card art)
- [ ] Online multiplayer over WebSockets
- [ ] Matchmaking by rating

## Tech stack

Java 21 · libGDX (LWJGL3 desktop backend) · Gradle · Jackson · IntelliJ IDEA

## Running it

Requires JDK 21.

```bash
./gradlew lwjgl3:run     # launch the desktop game
./gradlew lwjgl3:jar     # build a runnable jar in lwjgl3/build/libs
./gradlew test           # run unit tests
```

(On Windows, use `gradlew.bat` in place of `./gradlew`.)

## Game rules

- [Reference Sheet](https://docs.google.com/document/d/19DS2LbG061Gx649yVb4Ibzd81kmOYZEYzPr1OzUAi7c/edit?tab=t.0): quick reference designed to be used during play
- Full rulebook (private)
- Video tutorial (coming soon)

---

*Project generated with [gdx-liftoff](https://github.com/libgdx/gdx-liftoff).*
