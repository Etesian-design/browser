// SPDX-License-Identifier: MPL-2.0
// Compiled into the app by brand/brand.gradle.
package org.mozilla.fenix.settings.about

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.core.content.getSystemService
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.mozilla.fenix.BuildConfig
import org.mozilla.fenix.R
import org.mozilla.fenix.databinding.FragmentAboutBinding
import org.mozilla.fenix.settings.about.AboutItemType.SUPPORT
import org.mozilla.geckoview.BuildConfig as GeckoViewBuildConfig

/** The version, and what the app is based on. A long press on the version copies the numbers a bug report needs. */
internal fun Fragment.etesianHeader(binding: FragmentAboutBinding) {
    val version = getString(R.string.etesian_about_version)
    binding.aboutText.text = version
    binding.aboutContent.text = getString(R.string.about_content)
    binding.aboutText.setOnLongClickListener {
        val build =
            "${getString(R.string.firefox)} $version, ${BuildConfig.BUILD_DATE}, " +
                "GeckoView ${GeckoViewBuildConfig.MOZ_APP_VERSION}-${GeckoViewBuildConfig.MOZ_APP_BUILDID}, " +
                "Android ${Build.VERSION.RELEASE}"
        requireContext().getSystemService<ClipboardManager>()?.setPrimaryClip(ClipData.newPlainText(version, build))
        true
    }
}

/** What there is to read, on our pages. The lists of what we change are there and not here, to keep this page short. */
internal fun Fragment.etesianRows(): List<AboutPageItem> {
    fun page(title: Int, url: Int) = AboutPageItem(AboutItem.ExternalLink(SUPPORT, getString(url)), getString(title))
    return listOf(
        page(R.string.etesian_about_changes, R.string.etesian_about_changes_url),
        page(R.string.etesian_about_source, R.string.etesian_about_source_url),
        page(R.string.about_privacy_notice, R.string.etesian_about_privacy_url),
        AboutPageItem(AboutItem.Libraries, getString(R.string.etesian_about_licences)),
    )
}

/** Mozilla's page has the licences of the engine and of Firefox's own code; the list has the app's other libraries. */
internal fun Fragment.etesianLicences(openMozillas: () -> Unit, openLibraries: () -> Unit) {
    MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.etesian_about_licences)
        .setItems(R.array.etesian_about_licences) { _, which -> if (which == 0) openMozillas() else openLibraries() }
        .show()
}
