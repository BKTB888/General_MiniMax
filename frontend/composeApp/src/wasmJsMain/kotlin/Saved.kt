import kotlin.js.ExperimentalWasmJsInterop

// Browsers that block storage throw on any use of `localStorage`.

@OptIn(ExperimentalWasmJsInterop::class)
actual fun readSaved(key: String): String? =
    js("{ try { return localStorage.getItem(key) } catch { return null } }")

@OptIn(ExperimentalWasmJsInterop::class)
actual fun save(key: String, value: String) {
    js("{ try { localStorage.setItem(key, value) } catch {} }")
}
