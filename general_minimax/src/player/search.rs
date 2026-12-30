use std::{
    cell::RefCell,
    ops::DerefMut,
    time::{Duration, Instant},
};

use rayon::{iter::ParallelIterator, prelude::IntoParallelRefIterator};

use crate::{
    counters,
    player::{
        evals::{Evaluation, Score},
        players::Player,
        transposition_table::{TTBound, TTable, Table},
    },
    state::GameState,
};

pub trait Search<S: GameState>: Fn(&mut S, u8) -> Score + Sync + Sized {
    fn to_eval(self, depth: u8) -> impl Evaluation<S>
    where
        Self: Send,
    {
        move |state| self(&mut state.clone(), depth)
    }
    fn to_player(self, depth: u8) -> impl Player<S> {
        move |state: &S| {
            assert!(state.get_result().is_none(), "no move in a finished game");
            let ((game_move, _), counts) = state
                .candidate_moves()
                .par_iter()
                .copied()
                .map_init(
                    || state.clone(), // one clone per worker
                    |state, game_move| {
                        // SAFETY: the game isn't over, and `undo` returns each worker's clone to
                        // the state the candidate came from.
                        unsafe { state.make_move(game_move) };
                        // The search may run on another thread, so its counts come back with its
                        // score. Zero if it doesn't count.
                        let (result, counts) = counters::separately(|| self(state, depth));
                        state.undo();
                        ((game_move, result), counts)
                    },
                )
                // Ties keep the earlier move, as `min_by` would.
                .reduce_with(|a, b| {
                    (
                        if b.0.1.total_cmp(&a.0.1).is_lt() {
                            b.0
                        } else {
                            a.0
                        },
                        a.1 + b.1,
                    )
                })
                .expect("an unfinished game has a candidate");
            counters::add(counts);
            game_move
        }
    }
}
impl<S: GameState, F: Fn(&mut S, u8) -> Score + Sync> Search<S> for F {}

/// Takes a state, depth, alpha, beta and deadline; `None` means the deadline passed.
pub trait ABSearch<S: GameState>:
    Fn(&mut S, u8, Score, Score, Option<Instant>) -> Option<Score>
{
    fn to_eval(self, depth: u8) -> impl Evaluation<S>
    where
        Self: Sized + Send,
    {
        move |state| {
            self(
                &mut state.clone(),
                depth,
                Score::NEG_INFINITY,
                Score::INFINITY,
                None,
            )
            .unwrap()
        }
    }

    fn to_player(self, depth: u8) -> impl Player<S>
    where
        Self: Sized,
    {
        move |state: &S| self.find_best(&mut state.clone(), depth, None).0
    }

    /// `first` is searched before the other moves, if it's one of them.
    fn find_best(&self, state: &mut S, depth: u8, first: Option<S::Choice>) -> (S::Choice, Score) {
        self.find_best_until(state, depth, first, None).unwrap()
    }

    /// `find_best`, but `None` once `deadline` has passed, with `state` left as it was.
    fn find_best_until(
        &self,
        state: &mut S,
        depth: u8,
        first: Option<S::Choice>,
        deadline: Option<Instant>,
    ) -> Option<(S::Choice, Score)> {
        assert!(state.get_result().is_none(), "no move in a finished game");
        let moves = state.candidate_moves().to_front(first);
        let mut best_move = *moves.first().expect("an unfinished game has a candidate");

        let mut alpha = Score::NEG_INFINITY;
        let beta = Score::INFINITY;

        for game_move in moves {
            // SAFETY: the game isn't over, and `undo` restores the state the candidates came from.
            unsafe { state.make_move(game_move) };
            let score = self(state, depth, -beta, -alpha, deadline);
            state.undo();
            let score = -score?;
            if score >= beta {
                return Some((game_move, score)); // beta cutoff
            }
            if score > alpha {
                alpha = score;
                best_move = game_move;
            }
        }

        Some((best_move, alpha))
    }

    fn with_iterative(self, duration: Duration) -> impl Player<S>
    where
        Self: Sized,
    {
        move |state: &S| {
            let start = Instant::now();
            let deadline = start + duration;
            let mut depth = 0;
            // Depth 0 runs without the deadline, so there's always a move.
            let (mut game_move, mut result) = self.find_best(&mut state.clone(), depth, None);
            // How long the last two depths took.
            let mut prev = Duration::ZERO;
            let mut last = start.elapsed();

            // Only a win or loss is proven; a draw and an even score are both 0 and keep going,
            // so a drawn endgame deepens until the deadline or `u8::MAX`.
            while !result.is_infinite()
                && depth < u8::MAX
                && start.elapsed() + next_depth_time(prev, last) < duration
            {
                let depth_start = Instant::now();
                let Some(found) = self.find_best_until(
                    &mut state.clone(),
                    depth + 1,
                    Some(game_move),
                    Some(deadline),
                ) else {
                    break; // out of time; keeps the last completed depth's move
                };
                depth += 1;
                (game_move, result) = found;
                (prev, last) = (last, depth_start.elapsed());
            }

            println!("Depth: {depth}, Choice: {game_move}, Result: {result}");
            game_move
        }
    }
}
impl<S: GameState, F> ABSearch<S> for F where
    F: Fn(&mut S, u8, Score, Score, Option<Instant>) -> Option<Score>
{
}

/// Alpha-beta, counting into `counters` if `COUNT`.
pub fn alphabeta<S: GameState, const COUNT: bool>(eval: impl Evaluation<S>) -> impl ABSearch<S> {
    fn recursive<S: GameState, const COUNT: bool>(
        state: &mut S,
        depth: u8,
        mut alpha: Score,
        beta: Score,
        deadline: Option<Instant>,
        eval: &impl Evaluation<S>,
    ) -> Option<Score> {
        if COUNT {
            counters::node();
        }
        if let Some(result) = state.get_result() {
            return Some(result.score_for(state.current_player()));
        }

        if depth == 0 {
            return Some(eval(state));
        }

        // Past the leaves, which are most nodes, so the clock is read less often.
        if deadline.is_some_and(|deadline| Instant::now() >= deadline) {
            return None;
        }

        let mut best = Score::NEG_INFINITY;
        for (i, game_move) in state.candidate_moves().into_iter().enumerate() {
            // SAFETY: a finished game returned above, and `undo` restores the state the
            // candidates came from.
            unsafe { state.make_move(game_move) };
            let score = recursive::<S, COUNT>(state, depth - 1, -beta, -alpha, deadline, eval);
            state.undo();
            let score = -score?;
            best = best.max(score);
            alpha = alpha.max(score);
            if score >= beta {
                if COUNT {
                    counters::beta_cutoff(i == 0);
                }
                break; // beta cutoff
            }
        }

        Some(best)
    }

    move |state, depth, alpha, beta, deadline| {
        recursive::<S, COUNT>(state, depth, alpha, beta, deadline, &eval)
    }
}

/// Alpha-beta with a transposition table of `1 << S::TT_BITS` entries, kept across every
/// search the returned closure runs. Counts into `counters` if `COUNT`.
pub fn alphabeta_tt<S: GameState, const COUNT: bool>(eval: impl Evaluation<S>) -> impl ABSearch<S> {
    alphabeta_tt_sized::<S, COUNT>(eval, S::TT_BITS)
}

/// `alphabeta_tt` with a table of `1 << bits` entries instead, with `bits` at least 2.
pub fn alphabeta_tt_sized<S: GameState, const COUNT: bool>(
    eval: impl Evaluation<S>,
    bits: u8,
) -> impl ABSearch<S> {
    alphabeta_with_table::<S, COUNT>(eval, TTable::new(bits))
}

/// Alpha-beta storing its results in `table`, kept across every search the returned closure
/// runs. Counts into `counters` if `COUNT`.
pub fn alphabeta_with_table<S: GameState, const COUNT: bool>(
    eval: impl Evaluation<S>,
    table: impl Table<S::Choice>,
) -> impl ABSearch<S> {
    struct SearchState<E, T, const COUNT: bool> {
        eval: E,
        table: T,
    }
    impl<E, T, const COUNT: bool> SearchState<E, T, COUNT> {
        fn search<S: GameState>(
            &mut self,
            state: &mut S,
            depth: u8,
            mut alpha: Score,
            beta: Score,
            deadline: Option<Instant>,
        ) -> Option<Score>
        where
            E: Evaluation<S>,
            T: Table<S::Choice>,
        {
            if COUNT {
                counters::node();
            }
            if let Some(result) = state.get_result() {
                return Some(result.score_for(state.current_player()));
            }

            if depth == 0 {
                return Some((self.eval)(state));
            }

            // Past the leaves, which are most nodes, so the clock is read less often.
            if deadline.is_some_and(|deadline| Instant::now() >= deadline) {
                return None;
            }

            let state_hash = state.hash();
            let entry = self.table.get(state_hash);

            if let Some(entry) = entry
                && entry.depth >= depth
            {
                // A bound only cuts off; narrowing alpha with one could store a fail-low as exact.
                let cutoff = match entry.bound {
                    TTBound::Exact => true,
                    TTBound::Lower => entry.value >= beta,
                    TTBound::Upper => entry.value <= alpha,
                };
                if cutoff {
                    if COUNT {
                        counters::tt_cutoff();
                    }
                    return Some(entry.value);
                }
            }

            let mut best_move = entry.and_then(|entry| entry.best_move);
            let mut best = Score::NEG_INFINITY;
            let mut bound = TTBound::Upper;

            // Not found means a hash collision handed over another position's move.
            for (i, game_move) in state
                .candidate_moves()
                .to_front(best_move)
                .into_iter()
                .enumerate()
            {
                // SAFETY: a finished game returned above, and `undo` restores the state the
                // candidates came from.
                unsafe { state.make_move(game_move) };
                let score = self.search(state, depth - 1, -beta, -alpha, deadline);
                state.undo();
                // Returns before any `store`, so an aborted search leaves the table alone.
                let score = -score?;
                best = best.max(score);
                if score > alpha {
                    alpha = score;
                    best_move = Some(game_move);
                    bound = TTBound::Exact;
                }
                if score >= beta {
                    bound = TTBound::Lower;
                    if COUNT {
                        counters::beta_cutoff(i == 0);
                    }
                    break; // beta cutoff
                }
            }

            self.table.store(state_hash, depth, best, bound, best_move);
            Some(best)
        }
    }

    // The search is `Fn`, so storing into the table needs a `RefCell`.
    let search = RefCell::new(SearchState::<_, _, COUNT> { eval, table });
    move |state, depth, alpha, beta, deadline| {
        let mut search = search.borrow_mut();
        // The same for every root move of one search, and growing as the game goes on.
        search.table.set_generation(state.ply());
        search.search(state, depth, alpha, beta, deadline)
    }
}

trait ToFront<C: PartialEq>: DerefMut<Target = [C]> + Sized {
    /// `self` with `first` at the front and the others in order; unchanged if absent.
    fn to_front(mut self, first: Option<C>) -> Self {
        if let Some(i) = first.and_then(|first| self.iter().position(|m| *m == first)) {
            self[..=i].rotate_right(1);
        }
        self
    }
}
impl<C: PartialEq, M: DerefMut<Target = [C]>> ToFront<C> for M {}

/// The expected time of the next depth, given the last two depths took `prev` and `last`.
pub fn next_depth_time(prev: Duration, last: Duration) -> Duration {
    if prev.is_zero() {
        return last;
    }
    // Assumes each depth grows by the same factor as the last one did.
    let nanos = last.as_nanos() * last.as_nanos() / prev.as_nanos();
    Duration::from_nanos(nanos.try_into().unwrap_or(u64::MAX))
}

/// Minimax, counting into `counters` if `COUNT`.
pub fn minimax<S: GameState, const COUNT: bool>(eval: impl Evaluation<S> + Sync) -> impl Search<S> {
    fn recursive<S: GameState, const COUNT: bool>(
        state: &mut S,
        depth: u8,
        eval: &(impl Evaluation<S> + Sync),
    ) -> Score {
        if COUNT {
            counters::node();
        }
        if let Some(result) = state.get_result() {
            return result.score_for(state.current_player());
        }

        if depth == 0 {
            return eval(state);
        }

        // Its own copy, since carrying the counts through the reduction slows the plain search
        // down by about 10%.
        if !COUNT {
            return -state
                .candidate_moves()
                .par_iter()
                .copied()
                .map_init(
                    || state.clone(),
                    |state, game_move| {
                        // SAFETY: a finished game returned above, and `undo` returns each
                        // worker's clone to the state the candidate came from.
                        unsafe { state.make_move(game_move) };
                        let result = recursive::<S, COUNT>(state, depth - 1, eval);
                        state.undo();
                        result
                    },
                )
                .min_by(|a, b| a.total_cmp(b))
                .expect("an unfinished game has a candidate");
        }

        let (best, counts) = state
            .candidate_moves()
            .par_iter()
            .copied()
            .map_init(
                || state.clone(),
                |state, game_move| {
                    // SAFETY: as above.
                    unsafe { state.make_move(game_move) };
                    // A child may run on another thread, so its counts come back with its score.
                    let scored =
                        counters::separately(|| recursive::<S, COUNT>(state, depth - 1, eval));
                    state.undo();
                    scored
                },
            )
            .reduce_with(|a, b| {
                (
                    if b.0.total_cmp(&a.0).is_lt() {
                        b.0
                    } else {
                        a.0
                    },
                    a.1 + b.1,
                )
            })
            .expect("an unfinished game has a candidate");
        counters::add(counts);
        -best
    }

    move |state: &mut S, depth| recursive::<S, COUNT>(state, depth, &eval)
}
