// SPDX-License-Identifier: MPL-2.0
// Compiled into the app by brand/brand.gradle.
package org.mozilla.fenix.etesian

import android.app.Activity
import android.content.Intent
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import androidx.navigation.findNavController
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import mozilla.components.browser.state.search.SearchEngine
import mozilla.components.browser.state.state.selectedOrDefaultSearchEngine
import mozilla.components.feature.search.SearchQuestion
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.R
import org.mozilla.fenix.components.appstate.AppAction.SearchAction.SearchEngineSelected
import org.mozilla.fenix.customtabs.ExternalAppBrowserActivity
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.openToBrowser

/**
 * Asks which search engine to use, as long as the user has not chosen one: when the app is started from its icon, when
 * the address field is opened, and when a search is asked for in any other way. A link from another app just opens.
 *
 * @param firstStart false if Android only builds the activity again, for example after a change of language.
 */
class SearchChoice(private val activity: HomeActivity, private val firstStart: Boolean) : DefaultLifecycleObserver {
    private val plainStart = MutableSharedFlow<Unit>(replay = 1)

    override fun onCreate(owner: LifecycleOwner) {
        if (activity !is ExternalAppBrowserActivity) {
            if (firstStart) noticePlainStart(activity.intent)
            activity.addOnNewIntentListener(::noticePlainStart)
        }
        activity.lifecycleScope.launch {
            val fieldOpened =
                activity.components.appStore.stateFlow
                    .map { it.searchState.isSearchActive }
                    .distinctUntilChanged()
                    .filter { it }
            merge(plainStart, fieldOpened, SearchQuestion.waiting.filterNotNull()).collectLatest { askIfNeeded() }
        }
    }

    private fun noticePlainStart(intent: Intent?) {
        if (intent?.action == Intent.ACTION_MAIN) plainStart.tryEmit(Unit)
    }

    private suspend fun askIfNeeded() {
        val search = activity.components.core.store.stateFlow.first { it.search.complete }.search
        val chosen = search.selectedOrDefaultSearchEngine
        activity.withResumed {
            val shown = activity.supportFragmentManager.findFragmentByTag(SearchChoiceFragment.TAG) != null
            when {
                // Chosen in the meantime, for example in the settings.
                chosen != null -> answer(activity, chosen)
                !shown -> SearchChoiceFragment().showNow(activity.supportFragmentManager, SearchChoiceFragment.TAG)
            }
        }
    }

    companion object {
        /**
         * The one place that sets the search engine for the user's answer. If the phone's system ever has a setting for
         * the search engine of all apps, this is where to read it: in [askIfNeeded], before asking, and pass it here.
         */
        fun choose(activity: Activity, engine: SearchEngine) {
            activity.components.useCases.searchUseCases.selectSearchEngine(engine)
            val app = activity.components.appStore
            // The address field is open already: it goes on with this engine, suggestions too.
            if (app.state.searchState.isSearchActive) app.dispatch(SearchEngineSelected(engine, isUserSelected = false))
            answer(activity, engine)
        }

        /** Does the search that waited, if there is one, and shows it. */
        private fun answer(activity: Activity, engine: SearchEngine) {
            if (SearchQuestion.answer(engine)) activity.findNavController(R.id.container).openToBrowser()
        }
    }
}
