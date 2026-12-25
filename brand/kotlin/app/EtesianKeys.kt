// SPDX-License-Identifier: MPL-2.0
// Compiled into the app by brand/brand.gradle.
package org.mozilla.fenix.etesian

import android.content.Context
import android.content.res.Configuration
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.NavHostFragment
import mozilla.components.browser.state.selector.getNormalOrPrivateTabs
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction.BrowserToolbarEvent
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarStore
import mozilla.components.lib.state.helpers.StoreProvider.Companion.storeProvider
import mozilla.components.support.ktx.android.view.hideKeyboard
import org.mozilla.fenix.BrowserDirection
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.NavGraphDirections
import org.mozilla.fenix.R
import org.mozilla.fenix.browser.BrowserFragment
import org.mozilla.fenix.components.appstate.AppAction.FindInPageAction.FindInPageStarted
import org.mozilla.fenix.components.appstate.AppAction.SearchAction.SearchEnded
import org.mozilla.fenix.components.toolbar.DisplayActions.RefreshClicked
import org.mozilla.fenix.components.toolbar.PageOriginInteractions.OriginClicked as PageAddressClicked
import org.mozilla.fenix.components.toolbar.TabCounterInteractions.CloseCurrentTab
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.home.HomeFragment
import org.mozilla.fenix.home.toolbar.PageOriginInteractions.OriginClicked as StartPageAddressClicked

/**
 * What the app's window holds. Some keyboard apps take the keys of a real keyboard before the window has them, and
 * hand Ctrl+T straight to the page; only the view with the focus, and those around it, are asked earlier.
 */
open class KeysLayout(context: Context, attrs: AttributeSet) : LinearLayout(context, attrs) {
    private val activity = context as? HomeActivity

    override fun dispatchKeyEventPreIme(event: KeyEvent): Boolean =
        (activity != null && takesKey(activity, event)) || super.dispatchKeyEventPreIme(event)

    /** When the address field closes nothing has the focus: with a real keyboard, the page gets it back. */
    override fun clearChildFocus(child: View?) {
        super.clearChildFocus(child)
        if (resources.configuration.keyboard == Configuration.KEYBOARD_QWERTY) post(::focusPage)
    }

    private fun focusPage() {
        if (findFocus() != null) return
        val screen = activity?.screen()?.view ?: return
        (screen.findViewById(R.id.engineView) ?: screen).requestFocus()
    }
}

/** The keys whose press was a shortcut: their release is not for the page either. */
private val taken = mutableSetOf<Int>()

/**
 * The shortcuts of a desktop browser, on a page and on the start page. Each one does what the button for it does.
 * Everywhere else, and for every other key, this returns false and the key goes on its way.
 *
 * The engine doesn't tell the app whether a page has used a key, so a page can't have these for itself.
 */
internal fun takesKey(activity: HomeActivity, event: KeyEvent): Boolean {
    if (event.action != KeyEvent.ACTION_DOWN) return event.action == KeyEvent.ACTION_UP && taken.remove(event.keyCode)
    // A key that is held down does its work once.
    if (event.repeatCount > 0) return event.keyCode in taken
    taken -= event.keyCode
    val work = shortcut(event) ?: return false
    val screen = activity.screen() ?: return false
    taken += event.keyCode
    Shortcuts(activity, screen).work()
    return true
}

private fun shortcut(event: KeyEvent): (Shortcuts.() -> Unit)? {
    if (event.keyCode == KeyEvent.KEYCODE_TAB && event.hasModifiers(KeyEvent.META_CTRL_ON or KeyEvent.META_SHIFT_ON)) {
        return { goToTab(-1) }
    }
    if (!event.hasModifiers(KeyEvent.META_CTRL_ON)) return null
    return when (event.keyCode) {
        KeyEvent.KEYCODE_T -> Shortcuts::newTab
        KeyEvent.KEYCODE_W -> Shortcuts::closeTab
        KeyEvent.KEYCODE_L -> Shortcuts::editAddress
        KeyEvent.KEYCODE_R -> Shortcuts::reload
        KeyEvent.KEYCODE_F -> Shortcuts::findInPage
        KeyEvent.KEYCODE_TAB -> ({ goToTab(1) })
        else -> null
    }
}

/** The page or the start page, if that is what is shown: not settings, a list, or an app's page in a custom tab. */
private fun HomeActivity.screen(): Fragment? {
    val pages = supportFragmentManager.primaryNavigationFragment as? NavHostFragment ?: return null
    if (!pages.isAdded || pages.childFragmentManager.isStateSaved) return null
    val screen = pages.childFragmentManager.primaryNavigationFragment?.takeIf { it.view != null }
    return when (pages.navController.currentDestination?.id) {
        R.id.browserFragment -> screen as? BrowserFragment
        R.id.homeFragment -> screen as? HomeFragment
        else -> null
    }
}

private class Shortcuts(private val activity: HomeActivity, private val screen: Fragment) {
    private val components = activity.components
    private val appStore = components.appStore
    private val tabs = components.core.store
    private val onPage = screen is BrowserFragment

    /** Whether the address field is open for typing. */
    private val editing = appStore.state.searchState.isSearchActive

    fun newTab() = NavHostFragment.findNavController(screen)
        .navigate(NavGraphDirections.actionGlobalHome(focusOnAddressBar = true))

    // The start page is not a tab: there is nothing to close, to load again or to search in.
    fun closeTab() = onPageOnly { press(CloseCurrentTab) }

    fun reload() = onPageOnly { press(RefreshClicked(bypassCache = false)) }

    fun findInPage() = onPageOnly { appStore.dispatch(FindInPageStarted) }

    fun editAddress() {
        when {
            editing -> selectAll()
            onPage -> press(PageAddressClicked)
            else -> press(StartPageAddressClicked)
        }
    }

    /** The next tab, or the one before, in a ring. Private tabs have a ring of their own. */
    fun goToTab(step: Int) {
        val private = appStore.state.mode.isPrivate
        if (private && appStore.state.isPrivateScreenLocked) return
        val ring = tabs.state.getNormalOrPrivateTabs(private)
        if (ring.isEmpty()) return
        // The start page has its place behind the last tab, unless it only shows the address of a tab for a change.
        val here = if (onPage) tabs.state.selectedTabId else appStore.state.searchState.sourceTabId
        val from = ring.indexOfFirst { it.id == here }.takeIf { it >= 0 } ?: if (step > 0) -1 else ring.size
        if (editing) stopEditing()
        components.useCases.tabsUseCases.selectTab(ring[(from + step).mod(ring.size)].id)
        if (!onPage) activity.openToBrowser(BrowserDirection.FromHome)
    }

    /** Without the first line the keyboard app keeps the field that is gone, and swallows every key from then on. */
    private fun stopEditing() {
        activity.currentFocus?.run {
            hideKeyboard()
            clearFocus()
        }
        appStore.dispatch(SearchEnded)
    }

    private fun onPageOnly(work: () -> Unit) {
        if (onPage && !editing) work()
    }

    private fun press(button: BrowserToolbarEvent) {
        screen.storeProvider.get<BrowserToolbarStore>()?.dispatch(button)
    }

    /** The address field has the focus: it knows Ctrl+A. */
    private fun selectAll() {
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            activity.window.superDispatchKeyEvent(
                KeyEvent(0, 0, action, KeyEvent.KEYCODE_A, 0, KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON)
            )
        }
    }
}
