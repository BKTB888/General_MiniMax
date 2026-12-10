use std::hint::black_box;

use criterion::{Criterion, criterion_group, criterion_main};
use general_minimax::{
    state::GameState,
    utils::{node_ops, position},
};
use mancala::{eval, state::MancalaState};

/// The per-node operations every search repeats.
fn ops(c: &mut Criterion) {
    let state: MancalaState = position(0, 8);

    let mut group = c.benchmark_group("mancala_node_ops");
    node_ops(&mut group, state.clone(), eval);
    group.bench_function("hash", |b| b.iter(|| black_box(&state).hash()));
    group.finish();
}

criterion_group!(benches, ops);
criterion_main!(benches);
