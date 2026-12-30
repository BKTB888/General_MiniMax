#![feature(
    gca_const_items,
    gca_min_const_items,
    gca_macroless_args
)]
#![expect(incomplete_features)]

mod cli;
mod serve;

use clap::Parser;
use cli::Cli;

fn main() {
    // `Cli` always takes a game, but here the browser picks it.
    if std::env::args().nth(1).as_deref() == Some("serve") {
        // Without an address, only browsers on this computer can connect.
        let address = std::env::args().nth(2);
        serve::serve(address.as_deref().unwrap_or("127.0.0.1:9001"));
    } else {
        Cli::parse().run();
    }
}
