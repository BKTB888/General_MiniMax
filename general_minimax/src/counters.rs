//! What the searches do, counted, for finding out why one search is faster than another. Only the
//! searches made with `COUNT` count here, so the others pay nothing for it.

use std::{cell::Cell, ops::Add};

// Per thread, so games played in parallel each count their own.
thread_local! {
    static NODES: Cell<u64> = const { Cell::new(0) };
    static TT_CUTOFFS: Cell<u64> = const { Cell::new(0) };
}

#[derive(Debug, Clone, Copy, Default)]
pub struct Counts {
    /// Nodes the searches entered, leaves and finished games included.
    pub nodes: u64,
    /// Nodes the transposition table answered without searching them.
    pub tt_cutoffs: u64,
}

impl Add for Counts {
    type Output = Self;

    fn add(self, other: Self) -> Self {
        Counts {
            nodes: self.nodes + other.nodes,
            tt_cutoffs: self.tt_cutoffs + other.tt_cutoffs,
        }
    }
}

/// This thread's counts since its last call, which start again from zero. A search counts on
/// the thread it runs on.
pub fn take() -> Counts {
    Counts {
        nodes: NODES.take(),
        tt_cutoffs: TT_CUTOFFS.take(),
    }
}

/// Adds `counts` to this thread's.
pub fn add(counts: Counts) {
    NODES.with(|nodes| nodes.set(nodes.get() + counts.nodes));
    TT_CUTOFFS.with(|cutoffs| cutoffs.set(cutoffs.get() + counts.tt_cutoffs));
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
    NODES.with(|nodes| nodes.set(nodes.get() + 1));
}

/// Counts a node the transposition table answered.
pub fn tt_cutoff() {
    TT_CUTOFFS.with(|cutoffs| cutoffs.set(cutoffs.get() + 1));
}
