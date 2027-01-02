# connect_k

## Transposition table size

Connect 4 uses a 22-bit table (about 100 MiB). Only deep searches fill it: 20 bits is 10% slower
at depth 15 and 16, for a quarter of the memory, and no slower at depth 12. Time per game on an
i7-4770S, the faster of two runs that differed by up to 30%, with the bitboard state and
centre-first moves:

| | 16 bits | 18 bits | 20 bits | 22 bits | 24 bits |
|---|---|---|---|---|---|
| randy vs tt:12 | 0.40 s | 0.35 s | 0.38 s | 0.40 s | 0.56 s |
| tt:13 vs tt:14 | 3.40 s | 2.64 s | 2.58 s | 2.55 s | 2.83 s |
| tt:15 vs tt:16 | 16.2 s | 10.4 s | 9.7 s | 8.8 s | 8.8 s |
| peak memory, randy vs tt:12 | 5 MiB | 10 MiB | 28 MiB | 100 MiB | 388 MiB |

The thesis repo's (`general-minimax-thesis`) measurements up to `d4a0def` are from before the
bitboards, when the same depth took about 25 times as long.

## Measuring

```
cargo run --release -p app -- connect4 --p1 randy:42 --p2 alphabeta-tt:12 --games 10
cargo run --release -p app -- connect4 --p1 alphabeta-tt:13 --p2 alphabeta-tt:14
cargo run --release -p app -- connect4 --p1 alphabeta-tt:15 --p2 alphabeta-tt:16
cargo run --release -p app -- connect4 --p1 randy:42 --p2 iterative-tt:10 --games 30
```

Against `randy`, `iterative-tt:10` wins in about 25 ms a game, too quickly for its depth to
compare tables.
