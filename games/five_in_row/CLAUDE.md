# five_in_row

## Transposition table size

`TT_BITS` is 22. 20 is 4% faster on `tt:3 vs tt:4` but 68% slower on `tt:4 vs tt:5` and
twice as slow on `tt:4 vs tt:6`, and 24 is no faster than 22 on `tt:4 vs tt:5` (table below).
In September a 16-bit table was 1-2% faster against `randy`, but iterative search reached less
deep; not re-measured.

## Where the time goes

In games against `randy` at depth 3, `Map::place` and `Map::undo` take about 83% of the
samples, the evaluation 6%, and the search with its table about 9%. The board is where the
search can get faster. Forcing `place` and `undo` inline made games 7% slower.

## Measuring

Games against `randy` stay short and the HashMap small, so the long games are between two
table players. In September the HashMap passed 2.9 GB on `tt:4 vs tt:6`, so run that one only
with memory to spare:

```
cargo run --release -p app -- five-in-row --p1 randy:42 --p2 alphabeta-tt:4 --games 10
cargo run --release -p app -- five-in-row --p1 alphabeta-tt:3 --p2 alphabeta-tt:4 --games 1
cargo run --release -p app -- five-in-row --p1 alphabeta-tt:4 --p2 alphabeta-tt:5 --games 1
cargo run --release -p app -- five-in-row --p1 alphabeta-tt:4 --p2 alphabeta-tt:6 --games 1
```

Time per game and peak memory on an 8 GB M3, one run each, by `measurements/tt.sh` in the
thesis repo, `general-minimax-thesis` (`measurements/RESULTS.md` steps 219–234). The HashMap is `ac1bc86`, the table `8262296` with
`TT_BITS` rewritten; the HashMap's `tt:4 vs tt:6` waits for a run with a memory cap:

| | HashMap | 18 bits | 20 bits | 22 bits | 24 bits |
|---|---|---|---|---|---|
| randy vs tt:4 | 77.9 ms | 75.6 ms | 77.9 ms | 85.5 ms | 89.5 ms |
| tt:3 vs tt:4 | 678 ms, 103 MiB | 961 ms, 14 MiB | 719 ms, 50 MiB | 751 ms, 195 MiB | 798 ms, 771 MiB |
| tt:4 vs tt:5 | 15.4 s, 803 MiB | | 26.9 s, 50 MiB | 16.0 s, 195 MiB | 16.0 s, 772 MiB |
| tt:4 vs tt:6 | | | 79.6 s, 50 MiB | 37.6 s, 195 MiB | |

`cargo bench -p five_in_row --bench search` has `alphabeta_tt_search` down to depth 6, where
in September the HashMap and the table still tied: one search doesn't fill a table. `--bench full_game`
plays `tt:3 vs tt:4` and `tt:4 vs tt:5`, which takes about 3 minutes per build.
