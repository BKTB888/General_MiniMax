//! What the searches do, counted, for finding out why one search is faster than another. Only the
//! searches made with `COUNT` count here, so the others pay nothing for it.

use std::{cell::Cell, ops::Add};

// Per thread, so games played in parallel each count their own.
thread_local! {
    static COUNTS: Cell<Counts> = const { Cell::new(Counts::ZERO) };
}

#[derive(Debug, Clone, Copy, Default)]
pub struct Counts {
    /// Nodes the searches entered, leaves and finished games included.
    pub nodes: u64,
    /// Nodes left after a move scored at least beta.
    pub beta_cutoffs: u64,
    /// The beta cutoffs made by the first move tried, which good move ordering makes most.
    pub first_move_cutoffs: u64,
    /// Nodes the transposition table answered without searching them.
    pub tt_cutoffs: u64,
}

impl Counts {
    const ZERO: Self = Counts {
        nodes: 0,
        beta_cutoffs: 0,
        first_move_cutoffs: 0,
        tt_cutoffs: 0,
    };
}

impl Add for Counts {
    type Output = Self;

    fn add(self, other: Self) -> Self {
        Counts {
            nodes: self.nodes + other.nodes,
            beta_cutoffs: self.beta_cutoffs + other.beta_cutoffs,
            first_move_cutoffs: self.first_move_cutoffs + other.first_move_cutoffs,
            tt_cutoffs: self.tt_cutoffs + other.tt_cutoffs,
        }
    }
}

/// This thread's counts since its last call, which start again from zero. A search counts on
/// the thread it runs on.
pub fn take() -> Counts {
    COUNTS.take()
}

/// Adds `counts` to this thread's.
pub fn add(counts: Counts) {
    COUNTS.set(COUNTS.get() + counts);
}

/// Runs `f` and returns what it counted, leaving this thread's counts as they were, for work
/// that other threads may run.
pub fn separately<T>(f: impl FnOnce() -> T) -> (T, Counts) {
    let before = take();
    let value = f();
    let counts = take();
    add(before);
    (value, counts)
}

/// Counts a node a search enters.
pub fn node() {
    update(|counts| counts.nodes += 1);
}

/// Counts a beta cutoff, `first` if the first move tried made it.
pub fn beta_cutoff(first: bool) {
    update(|counts| {
        counts.beta_cutoffs += 1;
        counts.first_move_cutoffs += u64::from(first);
    });
}

/// Counts a node the transposition table answered.
pub fn tt_cutoff() {
    update(|counts| counts.tt_cutoffs += 1);
}

fn update(change: impl FnOnce(&mut Counts)) {
    let mut counts = COUNTS.get();
    change(&mut counts);
    COUNTS.set(counts);
}
