// SPDX-License-Identifier: MPL-2.0
// Compiled into the app by brand/brand.gradle.
package org.mozilla.fenix.etesian

import android.content.DialogInterface
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.DialogFragment
import androidx.fragment.compose.content
import kotlin.random.Random
import mozilla.components.browser.state.search.SearchEngine
import mozilla.components.compose.base.button.FilledButton
import mozilla.components.feature.search.SearchQuestion
import mozilla.components.lib.state.ext.observeAsComposableState
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.theme.FirefoxTheme

/** Whose each engine is: the company, its country, and the owner if that is somebody else. */
private val OWNERS =
    mapOf(
        "baidu" to "Baidu, China",
        "bing" to "Microsoft, United States",
        "coccoc" to "Cốc Cốc, Vietnam",
        "ddg" to "DuckDuckGo, United States",
        "ecosia" to "Ecosia, Germany",
        "google" to "Google, United States",
        "qwant" to "Qwant, France (owned by Synfonium, France)",
        "seznam-cz" to "Seznam.cz, Czechia",
        "startpage" to "Startpage, Netherlands (owned by System1, United States)",
        "yahoo-jp" to "LY Corporation, Japan",
    )

/** The general search engines of the user's country, with none chosen and in an order that is new each time. */
class SearchChoiceFragment : DialogFragment() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NO_TITLE, R.style.EtesianPageDialog)
    }

    /** Back: nothing is chosen, a waiting search is dropped, and the question comes again. */
    override fun onCancel(dialog: DialogInterface) {
        super.onCancel(dialog)
        SearchQuestion.answer(null)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        content {
            FirefoxTheme {
                val all by requireComponents.core.store.observeAsComposableState { it.search.regionSearchEngines }
                val seed = rememberSaveable { Random.nextInt() }
                SearchChoicePage(
                    engines =
                        all.filter { it.isGeneral || it.id in OWNERS }
                            .sortedBy { Random(seed xor it.id.hashCode()).nextInt() },
                    onChoose = {
                        dismiss()
                        SearchChoice.choose(requireActivity(), it)
                    },
                )
            }
        }

    companion object {
        const val TAG = "EtesianSearchChoice"
    }
}

@Composable
private fun SearchChoicePage(engines: List<SearchEngine>, onChoose: (SearchEngine) -> Unit) {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.etesian_search_title),
                    modifier = Modifier.semantics { heading() },
                    fontWeight = FontWeight.Light,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.etesian_search_text),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(16.dp))
                Column(Modifier.selectableGroup()) {
                    engines.forEach { engine ->
                        EngineRow(engine, engine.id == chosen) { chosen = engine.id }
                        HorizontalDivider()
                    }
                }
            }
            FilledButton(
                text = stringResource(R.string.etesian_search_done),
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                enabled = engines.any { it.id == chosen },
                onClick = { engines.find { it.id == chosen }?.let(onChoose) },
            )
        }
    }
}

@Composable
private fun EngineRow(engine: SearchEngine, chosen: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(engine.icon.asImageBitmap(), contentDescription = null, Modifier.size(32.dp))
        Column(Modifier.weight(1f)) {
            Text(engine.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                // An engine that Mozilla adds later is not in our list: its address still says whose it is.
                text = OWNERS[engine.id] ?: engine.resultUrls.firstOrNull()?.let { Uri.parse(it).host }.orEmpty(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        RadioButton(selected = chosen, onClick = null)
        Spacer(Modifier.width(4.dp))
    }
}
