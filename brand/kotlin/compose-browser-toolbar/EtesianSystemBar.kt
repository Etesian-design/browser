// SPDX-License-Identifier: MPL-2.0
// Compiled into upstream's compose-browser-toolbar library by brand/brand.gradle.
package mozilla.components.compose.browser.toolbar

import android.app.PendingIntent
import android.content.Intent
import android.provider.Settings
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.WeakHashMap

/**
 * An Etesian phone has a toolbar of its own at the bottom of every app. While the browser's toolbar is on the screen the
 * phone is asked to leave its own out, or there would be two, each with a Back. Pages without our toolbar (settings,
 * bookmarks) keep the phone's. On any other phone this does nothing.
 */
@Composable
internal fun InPlaceOfThePhonesToolbar(activity: ComponentActivity?) {
    DisposableEffect(activity) {
        if (activity == null || !activity.hasEtesianToolbar()) return@DisposableEffect onDispose {}
        shown[activity] = (shown[activity] ?: 0) + 1
        activity.askForPhonesToolbar(false)
        // Again when the page is back in front: the phone's toolbar may have been started anew since.
        val again = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) activity.askForPhonesToolbar(false)
        }
        activity.lifecycle.addObserver(again)
        onDispose {
            activity.lifecycle.removeObserver(again)
            shown[activity] = (shown[activity] ?: 1) - 1
            activity.giveBackSoon()
        }
    }
}

/** How many of our toolbars each activity shows: for a moment two, while one page takes the place of another. */
private val shown = WeakHashMap<ComponentActivity, Int>()

private const val SOON_MS = 250L

/** Not at once: the next page may bring its own toolbar, and with the keyboard up ours is only away for a while. */
private fun ComponentActivity.giveBackSoon() {
    window.decorView.postDelayed({
        val typing = window.decorView.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true
        when {
            isDestroyed || (shown[this] ?: 0) > 0 -> Unit
            typing -> giveBackSoon()
            else -> askForPhonesToolbar(true)
        }
    }, SOON_MS)
}

/** The phone's toolbar is there, and at the bottom (it can also be a strip at the side, which is in nobody's way). */
private fun ComponentActivity.hasEtesianToolbar() =
    Settings.Secure.getInt(contentResolver, "etesian_bottom_bar", 0) == 1 &&
        Settings.Secure.getInt(contentResolver, "etesian_toolbar_mode", 0) != 1

private fun ComponentActivity.askForPhonesToolbar(show: Boolean) {
    val action = "com.bompotis.etesian.toolbar." + if (show) "CLEAR" else "SET"
    // The phone takes this only from the app that the page belongs to, and knows it by the pending intent's maker.
    val from = PendingIntent.getBroadcast(this, 0, Intent(action).setPackage(packageName), PendingIntent.FLAG_IMMUTABLE)
    sendBroadcast(
        Intent(action)
            .setPackage("com.android.systemui")
            .putExtra("task", taskId)
            .putExtra("component", componentName.flattenToString())
            .putExtra("hidden", !show)
            .putExtra("callback", from),
    )
}
