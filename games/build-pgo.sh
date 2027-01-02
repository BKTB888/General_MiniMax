#!/usr/bin/env bash
# Builds target/app-fast: the app optimized for this CPU and with a profile of real games.
# Needs the llvm-tools rustup component. Run it again after changing the engine.
# Example: games/build-pgo.sh && target/app-fast serve
set -euo pipefail

cd "$(dirname "$0")/.."

out=$PWD/target/pgo
app=$out/release/app
profdata=$(rustc --print target-libdir)/../bin/llvm-profdata
# RUSTFLAGS replaces the flags in .cargo/config.toml, so they are repeated here.
flags="-Znext-solver=globally -Ctarget-cpu=native"

# Recordings of older code would be merged in with the new ones.
rm -rf "$out/recordings"

RUSTFLAGS="$flags -Cprofile-generate=$out/recordings" \
    cargo build --release -p app --target-dir "$out"

"$app" connect4 --p1 randy:1 --p2 alphabeta-tt:10 --games 5
"$app" mancala --p1 randy:1 --p2 alphabeta-tt:8 --games 20
"$app" five-in-row --p1 randy:1 --p2 alphabeta-tt:3 --games 10
# Some Hive games never end.
"$app" hive --p1 randy:1 --p2 alphabeta-tt:3 --games 3 --max-plies 60

"$profdata" merge -o "$out/app.profdata" "$out/recordings"

RUSTFLAGS="$flags -Cprofile-use=$out/app.profdata" \
    cargo build --release -p app --target-dir "$out"

# A running binary can't be written to, only replaced.
rm -f target/app-fast
cp "$app" target/app-fast
echo "Built target/app-fast"
