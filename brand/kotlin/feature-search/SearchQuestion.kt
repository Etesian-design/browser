// SPDX-License-Identifier: MPL-2.0
// Compiled into upstream's feature-search library by brand/brand.gradle.
package mozilla.components.feature.search

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import mozilla.components.browser.state.search.SearchEngine

/** A search that was asked for before the user chose a search engine. It waits here for the answer. */
object SearchQuestion {
    private val search = MutableStateFlow<((SearchEngine) -> Unit)?>(null)

    val waiting: StateFlow<((SearchEngine) -> Unit)?> = search.asStateFlow()

    /** Asks the user for a search engine, then does [run] with it. */
    fun ask(run: (SearchEngine) -> Unit) {
        search.value = run
    }

    /**
     * Does the waiting search with [engine], or drops it if the user gave no answer.
     *
     * @return whether a search was done.
     */
    fun answer(engine: SearchEngine?): Boolean {
        val run = search.value ?: return false
        search.value = null
        if (engine != null) run(engine)
        return engine != null
    }
}
