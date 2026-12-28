// SPDX-License-Identifier: MPL-2.0
// Compiled into the app by brand/brand.gradle.
package org.mozilla.fenix.etesian

import android.app.ActivityManager.TaskDescription
import android.os.Build
import android.view.Display
import androidx.core.app.MultiWindowModeChangedInfo
import androidx.core.util.Consumer
import androidx.fragment.app.Fragment
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import android.content.res.Configuration
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import mozilla.components.browser.state.selector.selectedTab
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.R
import org.mozilla.fenix.browser.BaseBrowserFragment
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.isTallWindow
import org.mozilla.fenix.ext.isWideWindow
import org.mozilla.fenix.home.HomeFragment

/**
 * On a phone's screen the address field and the tools are at the bottom and slide away; in a window on a desktop, on a
 * second display and on a large screen they are at the top and stay. This follows the window from one to the other.
 */
class EtesianWindow(private val activity: HomeActivity) : DefaultLifecycleObserver {
    /** What decides about the layout. */
    private data class Shape(val desktop: Boolean, val wide: Boolean, val tall: Boolean)

    private var shape = measure()
    private val strip = EtesianGestureStrip(activity)

    override fun onCreate(owner: LifecycleOwner) {
        apply(shape)
        strip.start()
        val configuration = Consumer<Configuration> { follow() }
        val multiWindow = Consumer<MultiWindowModeChangedInfo> { follow() }
        activity.addOnConfigurationChangedListener(configuration)
        activity.addOnMultiWindowModeChangedListener(multiWindow)
        activity.lifecycleScope.launch {
            activity.components.core.store.stateFlow
                .map { state -> state.selectedTab?.content?.takeUnless { it.private }?.title.orEmpty() }
                .distinctUntilChanged()
                .collect(::setTitle)
        }
    }

    // Another window of the app, such as a page opened from a different app, may have had another shape meanwhile.
    override fun onStart(owner: LifecycleOwner) = follow()

    private fun follow() {
        // The small floating picture of a video is not a window to lay the app out for.
        if (activity.isInPictureInPictureMode) return
        val now = measure()
        val before = shape
        shape = now
        apply(now)
        if (now != before) activity.window.decorView.post(::rebuildPage)
    }

    private fun apply(shape: Shape) {
        desktop = shape.desktop
        wide = shape.wide
        upright = shape.tall && !shape.wide
        strip.update()
    }

    private fun measure(): Shape {
        val wide = activity.isWideWindow()
        val tall = activity.isTallWindow()
        return Shape(desktop = (wide && tall) || onOtherDisplay() || floats(), wide = wide, tall = tall)
    }

    @Suppress("DEPRECATION")
    private fun onOtherDisplay() = activity.windowManager.defaultDisplay.displayId != Display.DEFAULT_DISPLAY

    /** A window that is smaller than the screen in both directions floats; one half of a split screen does not. */
    private fun floats(): Boolean {
        if (!activity.isInMultiWindowMode || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val window = activity.windowManager.currentWindowMetrics.bounds
        val screen = activity.windowManager.maximumWindowMetrics.bounds
        return window.width() < screen.width() && window.height() < screen.height()
    }

    /** Builds the visible page's view again, with the toolbars in their new places. The tabs and the page stay. */
    private fun rebuildPage() {
        // Not there yet, or gone again, when Android makes the window anew for its new size: nothing to build again.
        val pages = activity.supportFragmentManager.primaryNavigationFragment?.takeIf { it.isAdded } ?: return
        val manager = pages.childFragmentManager
        val page: Fragment = manager.primaryNavigationFragment ?: return
        if (manager.isStateSaved || !(page is BaseBrowserFragment || page is HomeFragment)) return
        manager.beginTransaction().detach(page).commitNow()
        // Taking a page off also takes away its place as the one that the Back button and the navigation look at.
        manager.beginTransaction().attach(page).setPrimaryNavigationFragment(page).commitNow()
    }

    /** The title bar of a window, and the list of recent apps, show the page's title. Never that of a private one. */
    private fun setTitle(page: String) {
        val title = page.ifBlank { activity.getString(R.string.app_name) }
        activity.title = title
        activity.setTaskDescription(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                TaskDescription.Builder().setLabel(title).build()
            } else {
                @Suppress("DEPRECATION") TaskDescription(title)
            }
        )
    }

    companion object {
        @Volatile
        internal var desktop = false
            private set

        @Volatile
        internal var wide = false
            private set

        /** Tall and narrow, as a phone held upright: the only shape in which the tools have a bar of their own. */
        @Volatile
        internal var upright = false
            private set
    }
}

/** The user's setting on a phone's screen; in a desktop window and on a large screen, [value] whatever the setting. */
internal fun <T> ReadWriteProperty<T, Boolean>.onDesktop(value: () -> Boolean) =
    object : ReadWriteProperty<T, Boolean> {
        override fun getValue(thisRef: T, property: KProperty<*>) =
            if (EtesianWindow.desktop) value() else this@onDesktop.getValue(thisRef, property)

        override fun setValue(thisRef: T, property: KProperty<*>, value: Boolean) =
            this@onDesktop.setValue(thisRef, property, value)
    }
