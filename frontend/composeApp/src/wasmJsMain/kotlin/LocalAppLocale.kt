import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.intl.Locale
import kotlin.js.ExperimentalWasmJsInterop

actual object LocalAppLocale {
    private val LocalAppLocale = staticCompositionLocalOf { Locale.current }

    actual val current: String
        @Composable get() = LocalAppLocale.current.language

    @Composable
    actual fun Provider(tag: String?, content: @Composable () -> Unit) {
        setCustomLocale(tag)
        CompositionLocalProvider(LocalAppLocale provides Locale.current, content)
    }
}

/** Needs the `navigator.languages` override in `index.html`. */
@OptIn(ExperimentalWasmJsInterop::class)
private fun setCustomLocale(tag: String?) {
    js(
        """
        if (window.__customLocale !== tag) {
            window.__customLocale = tag;
            // Compose only reads the languages again after this event.
            window.dispatchEvent(new Event("languagechange"));
        }
        """
    )
}
