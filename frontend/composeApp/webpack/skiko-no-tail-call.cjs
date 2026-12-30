/** Webpack loader for `skiko.mjs` that keeps its calls into Wasm from being tail calls. */
module.exports = function (source) {
    const calls = source.split("= loadedWasm._[").length - 1;
    let wrapped = 0;
    const result = source.replace(
        /\(\.\.\.a\) => (\(\w+ = loadedWasm\._\["\w+"\]\)\(\.\.\.a\))/g,
        (_, call) => {
            wrapped++;
            // A return inside `try` is never a tail call, and minifying keeps the `try`.
            return `(...a) => { try { return ${call} } catch (e) { throw e } }`;
        },
    );
    if (wrapped === 0 || wrapped !== calls) {
        throw new Error(`Wrapped ${wrapped} of ${calls} Skiko calls, so Safari 27.2 may draw nothing`);
    }
    return result;
};
