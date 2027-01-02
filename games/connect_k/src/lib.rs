#![feature(
    gca_const_items,
    gca_min_const_items,
    gca_macroless_args
)]
#![expect(incomplete_features)]

mod evaluation;
pub mod state;

pub use evaluation::eval;
