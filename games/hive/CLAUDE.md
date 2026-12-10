# hive

## Games that never end

A draw by repetition only looks 32 plies back (`is_repetition`, like nokamute), so a game that
cycles with a longer period never ends. With seed 42, game 7 of
`app hive --p1 alphabeta:1 --p2 randy:42 --games 100` reaches a position where randy has no
legal move and passes every turn, while alphabeta:1, which always picks the same move in the
same position, walks a 42-ply cycle. It was still going past ply 470 000.

Measurements against randy therefore pass `--max-plies`, which stops such a game and counts it
as inconclusive.

## Repetition checks only every 4th position

`is_repetition` steps by 4, on the grounds that a position can only recur every 4 plies. That
makes the period at least 4, not a multiple of 4: when one side passes and the other walks a
5-move cycle, the period is 10 plies, and within 32 plies stepping by 4 sees only one repeat
(at 20) where nokamute's step of 2 sees two (10, 20, 30). The thesis's Hive hash section
repeats the same reasoning.
