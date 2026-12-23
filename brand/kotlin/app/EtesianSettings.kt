// SPDX-License-Identifier: MPL-2.0
// Compiled into the app by brand/brand.gradle.
package org.mozilla.fenix.etesian

import androidx.core.content.edit
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.components

/** Of Homepage: what our start page never shows. */
private val NOT_ON_THE_START_PAGE = listOf(
    R.string.pref_key_wallpapers,
    R.string.pref_key_enable_contile,
    R.string.pref_key_privacy_report,
    R.string.pref_key_pocket_homescreen_recommendations,
    R.string.pref_key_pocket_sponsored_stories,
)

/** Of Customize: in a desktop window the toolbar is at the top and stays, and a wide one has the tab bar. */
private val NOT_ON_A_DESKTOP = listOf(
    R.string.pref_key_customization_category_toolbar,
    R.string.pref_key_tab_strip_show,
    R.string.pref_key_tab_strip_location,
    R.string.pref_key_dynamic_toolbar,
)

private val CHOSEN_FOR_THE_PHONE = listOf(
    R.string.pref_key_toolbar_top,
    R.string.pref_key_toolbar_bottom,
    R.string.pref_key_tab_strip_show,
    R.string.pref_key_tab_bar_top,
    R.string.pref_key_tab_bar_bottom,
    R.string.pref_key_dynamic_toolbar,
)

internal fun PreferenceFragmentCompat.hideUnusedHomeRows() = hide(NOT_ON_THE_START_PAGE)

/**
 * In a desktop window the rows above are hidden. Upstream's [setUp] also stores what it shows in them, which would be the
 * desktop's layout: what the user chose for the phone's screen is put back.
 */
internal fun PreferenceFragmentCompat.setUpToolbarRows(setUp: () -> Unit) {
    if (!EtesianWindow.desktop) return setUp()
    val stored = requireContext().components.settings.preferences
    val keys = CHOSEN_FOR_THE_PHONE.map(::getString)
    val chosen = keys.associateWith { if (stored.contains(it)) stored.getBoolean(it, false) else null }
    setUp()
    stored.edit { chosen.forEach { (key, value) -> if (value == null) remove(key) else putBoolean(key, value) } }
    hide(NOT_ON_A_DESKTOP)
}

private fun PreferenceFragmentCompat.hide(keys: List<Int>) = keys.forEach { key ->
    findPreference<Preference>(getString(key))?.let { row ->
        row.isVisible = false
        // A heading with nothing left under it goes too.
        row.parent?.takeIf { it != preferenceScreen && (0 until it.preferenceCount).none { i -> it.getPreference(i).isVisible } }
            ?.isVisible = false
    }
}
