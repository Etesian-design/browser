// SPDX-License-Identifier: MPL-2.0
// Searches without codes that tell the search engine which partner sent them. Compiled into upstream's feature-search
// library by brand/brand.gradle and used by SearchEngineReader.kt, which every engine of Mozilla's list passes through.
package mozilla.components.feature.search.storage

import android.net.Uri

/**
 * What an engine needs to understand a search: the encoding, the language, the kind of result and the form of the
 * answer. A list of what may stay, not of what must go, so that a code Mozilla adds to its list later is dropped too.
 */
private val NEEDED =
    setOf(
        "action", "c", "da", "ds", "ei", "enc", "fmt", "format", "fxjson", "ie", "lang", "locale", "namespace",
        "nodescription", "noqueryurls", "of", "shortquery", "sid", "sort", "st", "td", "type", "variant", "w", "what",
        "where",
    )

/** "client" is a partner code in searches, but these two values are the name of the answer's form in suggestions. */
private val ANSWER_FORMS = setOf("client=firefox", "client=opensearch")

internal fun Uri.withoutPartnerCodes(): Uri {
    val kept =
        encodedQuery.orEmpty().split('&').filter {
            it.substringBefore('=').lowercase() in NEEDED || it in ANSWER_FORMS || "searchTerms" in it
        }
    return buildUpon().encodedQuery(kept.joinToString("&").ifEmpty { null }).build()
}
