# connect_k

## Transposition table size

Connect 4 uses a 20-bit table (26 MiB). With its own evaluation a game fills smaller tables:
16 bits makes games 64% slower, and 22 or 24 bits are no faster than 20. Measured by the thesis
repo's (`general-minimax-thesis`) `measurements/tt.sh` on `d4a0def` with `TT_BITS` rewritten,
steps 239–257 of `measurements/RESULTS.md` there (one run each):

| | 14 bits | 16 bits | 18 bits | 20 bits | 22 bits | 24 bits |
|---|---|---|---|---|---|---|
| randy vs tt:12, per game | 6.84 s | 4.32 s | 3.06 s | 2.63 s | 2.65 s | 2.57 s |
| tt:11 vs tt:12 | 5.59 s | 3.84 s | 2.92 s | 2.73 s | 2.85 s | 2.86 s |
| peak memory, randy vs tt:12 | 2 MiB | 5 MiB | 8 MiB | 26 MiB | 98 MiB | 387 MiB |

Measurements made before `644595c` used `stupid_eval`, which scored every unfinished position
the same; their games were much shorter and never filled a 16-bit table.

## Measuring

```
cargo run --release -p app -- connect4 --p1 randy:42 --p2 alphabeta-tt:12 --games 10
cargo run --release -p app -- connect4 --p1 alphabeta-tt:11 --p2 alphabeta-tt:12
cargo run --release -p app -- connect4 --p1 randy:42 --p2 iterative-tt:10 --games 30
```

Against `randy`, `iterative-tt:10` wins in about 25 ms a game, too quickly for its depth to
compare tables.
