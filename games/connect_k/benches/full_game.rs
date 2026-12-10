#![feature(
    gca_const_items,
    gca_min_const_items,
    gca_macroless_args
)]
#![expect(incomplete_features)]

use connect_k::state::ConnectKState;
use criterion::{BenchmarkId, Criterion, criterion_group, criterion_main};
use general_minimax::{
    game::play_multiple,
    player::players::{creator_from_seed, randy},
};

type Connect4 = ConnectKState<7, 6>;

const GAMES: u32 = 100;

/// Whole games between seeded random players, from the empty board to a result.
fn full_game(c: &mut Criterion) {
    let start = Connect4::default();

    let mut group = c.benchmark_group("connect4_full_game");
    group.bench_function(BenchmarkId::new("random", GAMES), |b| {
        b.iter(|| {
            play_multiple(
                &start,
                [
                    Box::new(creator_from_seed(0, randy)),
                    Box::new(creator_from_seed(1, randy)),
                ],
                GAMES,
                false,
                false,
                false,
                None,
            )
        })
    });
    group.finish();
}

criterion_group!(benches, full_game);
criterion_main!(benches);
