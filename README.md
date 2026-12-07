# Kotlin Pawn Race Engine

A chess engine written in Kotlin for **Pawn Race**, originally built for an optional university competition (where the initial version finished **2nd place**) and later revisited to add bitboards, Zobrist hashing, and a transposition table.

## Rules of Pawn Race
* Both sides start with only pawns on their normal starting ranks (rank 2 for White, rank 7 for Black), following standard chess pawn rules (single/double push, diagonal captures, and en passant).
* Before the game starts, Black chooses one pawn to remove from each side (creating a gap on each starting rank, leaving 7 pawns per side).
* A player wins by promoting a pawn to the opposite end rank or capturing all opponent pawns. If a player has no legal moves, the game is a stalemate.
* During the competition, bots communicate with an auto-runner via `playGame()` in `PawnRace.kt`.

## Engine Evolution & Key Features
The codebase uses an `Engine` interface so different versions can be swapped and benchmarked head-to-head:

1. **`LegacyEngine`** — Original 3-day competition sprint submission (2nd place). Uses object-based board representation with negamax, alpha-beta pruning, quiescence search, and iterative deepening.
2. **`BitboardEngine` (no TT)** — Rewritten board representation using two 64-bit `Long` bitboards (White/Black pawns) with bitwise move generation and precomputed passed-pawn masks.
3. **`BitboardEngine` (+ Transposition Table)** — Adds 64-bit Zobrist hashing and a fixed-size transposition table ($2^{20}$ entries)

## How to Run
* **Play against the bot:** Run `main()` in `PawnRace.kt` (via IntelliJ or `./gradlew run`). Because `PawnRace.kt` follows the competition auto-runner I/O protocol, **even when the engine prints the starting gaps, you will need to type them back into the console to confirm** before the game begins.
* **Run benchmarks:** Run `main()` in `Benchmark.kt` to execute the 20-game head-to-head suite.
  
## Project Structure
* **`Bitboard.kt`** — 64-bit bitboard state, bitwise move generation, and win detection.
* **`BitboardEngine.kt`** — Main engine (negamax, alpha-beta pruning, quiescence search, iterative deepening, Zobrist hashing, and transposition table).
* **`BitboardTest.kt`** — Differential tests to verify bitboard functions same as original board (that uses an array of piece objects).
* **`Engine.kt`** — Common interface shared by all engine versions.
* **`Benchmark.kt`** — Automated head-to-head match runner across a fixed suite of starting gaps.
* **`PawnRace.kt`** — Entry point and auto-runner I/O protocol.
* **`LegacyEngine.kt`, `Game.kt`, `Board.kt`, `Player.kt`** — Original competition code kept for benchmarking and comparison. These were written during a 3-day sprint focused on speed rather than maintainability; for cleaner move generation and search code, start with `Bitboard.kt` and `BitboardEngine.kt`.
