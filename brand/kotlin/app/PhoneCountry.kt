// SPDX-License-Identifier: MPL-2.0
// Compiled into the app by brand/brand.gradle.
package org.mozilla.fenix.etesian

import android.content.Context
import android.telephony.TelephonyManager
import java.util.Locale
import mozilla.components.service.location.LocationService

/**
 * The country, to know which search engines to offer. Mozilla's builds ask Mozilla's location service, which needs
 * Mozilla's key. This asks the phone: its SIM card, its mobile network, or else its language. Nothing is sent.
 */
class PhoneCountry(private val context: Context) : LocationService {
    override suspend fun fetchRegion(readFromCache: Boolean): LocationService.Region {
        val phone = context.getSystemService(TelephonyManager::class.java)
        val code =
            listOf(phone?.simCountryIso, phone?.networkCountryIso, Locale.getDefault().country)
                .firstOrNull { it?.length == 2 } ?: "XX"
        return LocationService.Region(code.uppercase(Locale.ROOT), "")
    }

    override fun hasRegionCached(): Boolean = true
}
