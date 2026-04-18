# Minechess

A chess plugin for Paper Minecraft servers. Players can create and play full chess games directly in the game world — the board is built from blocks, pieces are represented by armor stands, and all standard chess rules are enforced.

> **Work in progress.** This is a proof of concept. There are no precompiled releases yet — you need to build from source.

---

![Chess board screenshot](screenshot.jpg)

---

## Features

- **In-world chessboard** — board rendered from wool blocks, chess pieces displayed as labeled armor stands facing each player from their own perspective
- **Full chess rule enforcement** via [chesslib](https://github.com/bhlangonijr/chesslib) — legal move validation, castling, en passant, checks, checkmates, stalemates, draws by repetition and insufficient material
- **Move interaction** — right-click to select a piece, right-click again to move; legal destination squares highlight in green, the last move highlights in yellow; pawn promotion opens a choice inventory (Queen, Rook, Bishop, Knight)
- **Time controls** — optional timer with increment support (e.g. `10+2`); remaining time shown in the action bar for both players, automatic loss on timeout
- **Scalable board** — configurable board size at creation time
- **Multiple concurrent games** — any number of games can run simultaneously on the same server
- **Sound & particle effects** — distinct sounds for moves, captures, checks and checkmate; particles on captures
- **Draw proposals and take-back requests** — either player can propose a draw or request to undo the last move; the opponent accepts or declines via clickable chat buttons
- **PGN export** — full game history exported as PGN at the end of every game, with a clickable chat message to copy it to clipboard

## Requirements

- Paper 1.21.x
- Java 21+

## Building from source

```bash
./gradlew shadowJar
```

The output jar will be in `build/libs/`. Drop it into your server's `plugins/` folder.

## Commands

| Command | Description |
|---|---|
| `/chess create [scale] [time] [increment]` | Create a new chessboard at your location. `scale` sets the block-per-square size, `time` sets initial seconds per player, `increment` adds seconds per move. |
| `/chess join` | Join an open game as the black player. |
| `/chess leave` | Leave your current game (counts as a loss if the game is in progress). |
| `/chess draw` | Propose a draw to your opponent. |
| `/chess draw accept` | Accept your opponent's draw offer. |
| `/chess draw decline` | Decline your opponent's draw offer. |
| `/chess takeback` | Request to undo the last move. |
| `/chess takeback accept` | Accept your opponent's take-back request. |
| `/chess takeback decline` | Decline your opponent's take-back request. |

## TODO

- [x] **Piece promotion choice** — let the player pick which piece to promote a pawn to instead of defaulting to queen
- [x] **Draw proposals and take-back requests** — in-game proposals between players
- [ ] **Persistent chessboards** — place boards on the map permanently; players walk up and join rather than creating a fresh board for every game
- [ ] **Matchmaking, ELO and stats** — ranked matchmaking, player rating system and a leaderboard
- [ ] **Board coordinate labels** — rank and file labels (A–H, 1–8) on the edges of the board
- [ ] **Custom piece models** — support for resource packs with custom 3D piece models instead of armor stands
- [ ] **Board appearance customization** — configurable block materials for squares, highlights and border
- [ ] **Spectator improvements** — dedicated spectator seats with a good viewing angle, spectator chat separated from players, move annotations visible to watchers
- [ ] **Game history persistence** — store completed games in a database so PGNs can be retrieved later

## License

This project is licensed under the Apache License 2.0 - see the [LICENSE](LICENSE) file for details.