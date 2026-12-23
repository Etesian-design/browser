// SPDX-License-Identifier: MPL-2.0
// Compiled into the app by brand/brand.gradle.
package org.mozilla.fenix.etesian

import androidx.navigation.findNavController
import mozilla.appservices.places.BookmarkRoot
import mozilla.components.compose.browser.toolbar.EtesianBackClicked
import mozilla.components.compose.browser.toolbar.EtesianToolbarEvent
import mozilla.components.compose.browser.toolbar.concept.Action
import mozilla.components.compose.browser.toolbar.concept.Action.ActionButton
import mozilla.components.compose.browser.toolbar.concept.Action.ActionButtonRes
import org.mozilla.fenix.NavGraphDirections
import org.mozilla.fenix.R
import mozilla.components.ui.icons.R as iconsR

private val bookmarksClicked = EtesianToolbarEvent { activity ->
    activity
        .findNavController(R.id.container)
        .navigate(NavGraphDirections.actionGlobalBookmarkFragment(BookmarkRoot.Mobile.id))
}

private val nothing = EtesianToolbarEvent {}

/** The start page has nothing to load again: its button is there, but grey, so that the others keep their places. */
private fun List<Action>.withRefresh(): List<Action> {
    if (isEmpty() || any { (it as? ActionButtonRes)?.contentDescription in REFRESH_OR_STOP }) return this
    val refresh =
        ActionButtonRes(
            drawableResId = iconsR.drawable.mozac_ic_arrow_clockwise_24,
            contentDescription = R.string.browser_menu_refresh,
            state = ActionButton.State.DISABLED,
            onClick = nothing,
        )
    return take(1) + refresh + drop(1)
}

private val REFRESH_OR_STOP = setOf(R.string.browser_menu_refresh, R.string.browser_menu_stop)

/**
 * Makes upstream's buttons the ones of the N9's toolbar: Back is always there and does what the phone's Back does, and
 * the bookmark button opens the list of bookmarks (a long press adds the page, or edits its bookmark).
 */
internal fun List<Action>.asEtesianBar(): List<Action> = withRefresh().map { action ->
    when ((action as? ActionButtonRes)?.drawableResId) {
        iconsR.drawable.mozac_ic_back_24 ->
            action.copy(state = ActionButton.State.DEFAULT, onClick = EtesianBackClicked)
        iconsR.drawable.mozac_ic_bookmark_24,
        iconsR.drawable.mozac_ic_bookmark_fill_24 ->
            action.copy(
                drawableResId = iconsR.drawable.mozac_ic_bookmark_tray_24,
                contentDescription = R.string.library_bookmarks,
                state = ActionButton.State.DEFAULT,
                onClick = bookmarksClicked,
                onLongClick = action.onClick.takeIf { action.state != ActionButton.State.DISABLED },
            )
        else -> action
    }
}
