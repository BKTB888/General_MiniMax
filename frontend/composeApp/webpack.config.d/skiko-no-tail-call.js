// Safari 27.2 draws nothing without this: https://bugs.webkit.org/show_bug.cgi?id=329421
config.module.rules.push({
    test: /skiko\.mjs$/,
    // Webpack runs in build/wasm/packages/<package>, four levels below frontend/.
    loader: require("path").resolve(__dirname, "../../../../composeApp/webpack/skiko-no-tail-call.cjs"),
});
