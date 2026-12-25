package io.github.benoit_prentout.nadremote

/** Look for an amp only while the screen is visible and no amp has said anything yet. */
fun shouldSearch(visible: Boolean, hasState: Boolean, scanning: Boolean): Boolean = visible && !hasState && !scanning

sealed interface ScanOutcome {
    /** The user left, or an amp answered in the meantime. */
    data object Ignore : ScanOutcome
    data object NoAmp : ScanOutcome
    data class Connect(val host: String) : ScanOutcome
    data class Choose(val hits: Map<String, String>) : ScanOutcome
}

/** What to do with a finished scan ([hits]: host to model). */
fun scanOutcome(hits: Map<String, String>, visible: Boolean, hasState: Boolean): ScanOutcome = when {
    !visible || hasState -> ScanOutcome.Ignore
    hits.isEmpty() -> ScanOutcome.NoAmp
    hits.size == 1 -> ScanOutcome.Connect(hits.keys.first())
    else -> ScanOutcome.Choose(hits)
}
