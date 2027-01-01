import androidx.compose.runtime.Composable

/** `label` is the language's name in itself, and `tag` its code. */
enum class Language(val label: String, val tag: String) {
    English("English", "en"),
    Hungarian("Magyar", "hu"),
}

/**
 * The language `stringResource` uses. Compose has no common way to set it yet:
 * https://youtrack.jetbrains.com/issue/CMP-4197
 */
expect object LocalAppLocale {
    /** The code of the language, without a region. */
    val current: String
        @Composable get

    /** Shows `content` in the language `tag`, or in the browser's own when it is null. */
    @Composable
    fun Provider(tag: String?, content: @Composable () -> Unit)
}
