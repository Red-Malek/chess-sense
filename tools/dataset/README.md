# ChessSense curated dataset

38 evaluation-training positions with reference verdicts, explanations, categories,
difficulty, game phase, accepted reference lines, source information and engine
verification. They reach the database through the Flyway migration
`backend/src/main/resources/db/migration/V11__seed_curated_positions.sql`, which is generated
from the files in this folder.

| File | What it is | Edited by |
|---|---|---|
| `positions.json` | The curated positions | a human (reviewer) |
| `engine-analysis.json` | Raw Stockfish output for every position and for the end position of every reference line | `analyze_positions.mjs` only |
| `analyze_positions.mjs` | Runs the engine with fixed settings | |
| `build_dataset.py` | Validates everything, writes the migration or an import file | |
| `test_build_dataset.py` | Tests of the validator; also checks the committed dataset | |

## Composition

* Verdicts: 12 `WHITE_BETTER`, 13 `EQUAL`, 13 `BLACK_BETTER`.
* Categories (a position can have several, "mixed" positions have two or three):
  Tactical 17, Technical 15, Positional 13, Defensive 7.
* Phases: 16 opening, 6 middlegame, 16 endgame. Difficulty: 10 easy, 20 intermediate, 8 advanced.
* Deliberately not only tactics: 13 positions are equal, several of them quiet structures
  (Berlin endgame, Carlsbad, IQP, Exchange Slav, Giuoco Pianissimo) or theoretical draws
  (Philidor, opposition, rook pawn, opposite-coloured bishops) where the skill is to *not*
  overestimate an extra pawn or a space advantage.

## Sources and licensing

No third-party database was imported. Opening positions are reached by well-known move
sequences (recorded in `source.moves_from_start`), endgames are standard theory positions or
were composed for ChessSense, and three positions are colour-reversed copies of others
(`*-black`). Chess positions and opening moves are facts; the explanations were written for
this project. `source.license` records this for every position.

The Lichess puzzle database (https://database.lichess.org/#puzzles) is a good place to look for
more candidates: it is released under CC0. Two conventions matter when converting it:

* the `FEN` column is the position *before the opponent's move*; the position to show is
  obtained by applying the first move of the `Moves` column to that FEN;
* the second move is the beginning of the solution, and the moves are in UCI notation.

A puzzle's solution does not establish a verdict on its own. Every new candidate must go
through the same engine check and human review as the existing positions.

## Verification workflow

1. **Engine analysis** (fixed settings, same for every position):
   Stockfish 19 WASM (npm package `stockfish@19.0.1`, single-threaded), depth 24, MultiPV 3,
   1 thread, 64 MB hash, `ucinewgame` between positions. Scores are stored from White's point
   of view. The end position of every reference line is analysed at depth 18.

   ```bash
   cd tools/dataset
   npm install                       # stockfish (GPL-3.0) and chess.js, not committed
   npm run analyse                   # writes engine-analysis.json (about 15-20 minutes)
   ```

2. **Validation** with `build_dataset.py --check`. A position marked `ENGINE_CHECKED` is
   rejected unless the engine score falls in the band of its verdict
   (`EQUAL` ≤ 0.50, decisive ≥ 1.20 pawns or a mate), the shallower search agrees, and the
   end position of every accepted line stays in the same band. Scores between 0.50 and 1.20
   are "unclear" and such positions are not used.

3. **Human review**: a person plays through each position, reads the explanation and the
   lines, and only then changes `verification.status` to `HUMAN_APPROVED`.
   **This step has not been done yet**: all 38 positions are `ENGINE_CHECKED`.

How the reference lines were chosen: the engine's MultiPV lines whose score is in the band of
the verdict, cut to 3 plies (2 for equal positions; mating lines in full). A line whose end
position left the band was removed (this removed one line of `french-advance` and the
whole `budapest-trap` candidate). Exact matching means a player's line is accepted only when
it equals one of these lines move for move; reviewers can add sound alternatives by hand,
after which `npm run analyse` must be re-run so the new line's end position is checked.

## Regenerating the migration

Never edit a migration that has been applied somewhere. To change the dataset, edit
`positions.json`, re-run the analysis if positions or lines changed, then write a **new**
migration with a version higher than every existing one:

```bash
pip install chess==1.11.2
python3 tools/dataset/build_dataset.py --check
python3 tools/dataset/build_dataset.py --sql backend/src/main/resources/db/migration --version 12 --name dataset_update
```

The generated SQL uses `ON CONFLICT DO NOTHING` and only adds categories and lines to rows it
created itself (matched on `source`), so it never overwrites existing data. Alternatively an
administrator can upload the same data through the API:

```bash
python3 tools/dataset/build_dataset.py --import-json /tmp/import.json
curl -X POST http://localhost:5000/api/admin/positions/import \
     -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" -d @/tmp/import.json
```

`tools/seed/generate_seed.py` (CSV, no reference lines) is superseded by this tool.
