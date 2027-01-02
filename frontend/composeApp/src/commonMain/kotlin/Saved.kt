/** What was saved as `key`, also before the page was last closed. Null if nothing was. */
expect fun readSaved(key: String): String?

/** Does nothing if the browser doesn't allow saving. */
expect fun save(key: String, value: String)
