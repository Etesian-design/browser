// SPDX-License-Identifier: MPL-2.0
// Compiled into the app by brand/brand.gradle.
package org.mozilla.fenix.etesian

import android.graphics.Color
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.navigation.fragment.NavHostFragment
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.browser.BrowserFragment
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.home.HomeFragment

/**
 * Where Android's gestures are on, the strip with their line is left black under the N9's toolbar, as in Etesian's
 * other apps, so that the toolbar ends over the line. With navigation buttons, on pages without the toolbar and on an
 * Etesian phone, which has a toolbar of its own, nothing changes.
 */
class EtesianGestureStrip(private val activity: HomeActivity) : FragmentManager.FragmentLifecycleCallbacks() {
    private val strip = View(activity).apply { setBackgroundColor(Color.BLACK) }
    private var pageHasToolbar = false
    private var systemColor: Int? = null

    fun start() {
        val decor = activity.window.decorView as ViewGroup
        decor.addView(strip, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, Gravity.BOTTOM))
        ViewCompat.setOnApplyWindowInsetsListener(strip) { _, insets ->
            update()
            insets
        }
        activity.supportFragmentManager.registerFragmentLifecycleCallbacks(this, true)
    }

    override fun onFragmentResumed(fm: FragmentManager, f: Fragment) {
        // Menus and questions lie over the page: it stays the one that decides.
        if (f is DialogFragment || f.parentFragment !is NavHostFragment) return
        pageHasToolbar = f is BrowserFragment || f is HomeFragment
        update()
    }

    fun update() {
        val height = if (pageHasToolbar && toolbarShown() && !onEtesian()) gestureLine() else 0
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return colorSystemBar(height > 0)
        // Null until the strip is in the window, which is told the shape of the window before that.
        val now = strip.layoutParams ?: return
        if (now.height != height) strip.updateLayoutParams { this.height = height }
    }

    /** The same condition as upstream's for its navigation bar, whose place the N9's toolbar takes. */
    private fun toolbarShown() =
        activity.components.settings.shouldUseExpandedToolbar && !EtesianWindow.desktop && EtesianWindow.upright

    private fun onEtesian() = Settings.Secure.getInt(activity.contentResolver, "etesian_bottom_bar", 0) == 1

    /** The height of the strip, or 0 with navigation buttons: those take taps, the line does not. */
    private fun gestureLine(): Int {
        val insets = ViewCompat.getRootWindowInsets(activity.window.decorView) ?: return 0
        val tappable = insets.getInsets(WindowInsetsCompat.Type.tappableElement()).bottom
        return if (tappable > 0) 0 else insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
    }

    /** Before Android 13 the page is not drawn behind the system's bars: the system paints the strip. */
    @Suppress("DEPRECATION")
    private fun colorSystemBar(black: Boolean) {
        val window = activity.window
        if (black && systemColor == null) {
            systemColor = window.navigationBarColor
            window.navigationBarColor = Color.BLACK
        } else if (!black) {
            systemColor?.let { window.navigationBarColor = it }
            systemColor = null
        }
    }
}
